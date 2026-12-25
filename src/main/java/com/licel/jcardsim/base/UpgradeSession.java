/*
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.licel.jcardsim.base;

import javacard.framework.ISO7816;
import javacard.framework.ISOException;
import javacard.framework.SystemException;
import org.globalplatform.upgrade.Element;
import org.globalplatform.upgrade.MappedElement;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * State of an ELF upgrade session (GlobalPlatform Card Specification
 * Amendment H), used by {@link org.globalplatform.upgrade.UpgradeManager}.
 */
public final class UpgradeSession {
    enum Phase { SAVING, CLEANUP, INSTALLATION, RESTORE, CONSOLIDATION }

    private final LoadFile previousLoadFile;
    private final Set<String> customPackages = new HashSet<String>();
    private final List<MappedUpgradeElement> mappedElements = new ArrayList<MappedUpgradeElement>();
    private Phase phase = Phase.SAVING;

    UpgradeSession(LoadFile previousLoadFile) {
        this.previousLoadFile = previousLoadFile;
        for (Module module : previousLoadFile.getModules()) {
            customPackages.add(module.getAppletClass().getPackage().getName());
        }
    }

    public LoadFile getPreviousLoadFile() {
        return previousLoadFile;
    }

    void enter(Phase phase) {
        this.phase = phase;
        if (phase == Phase.INSTALLATION) {
            for (MappedUpgradeElement element : mappedElements) {
                element.resetMapping();
            }
        }
    }

    void requirePhase(Phase required) {
        if (phase != required) {
            ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
        }
    }

    public Element createElement(byte type, short primitiveDataSize, short objectCount) {
        requirePhase(Phase.SAVING);
        if ((type != Element.TYPE_SIMPLE && type != Element.TYPE_MAPPED)
                || primitiveDataSize < 0 || objectCount < 0) {
            SystemException.throwIt(SystemException.ILLEGAL_VALUE);
        }
        if (type == Element.TYPE_SIMPLE) {
            return new UpgradeElement(this, primitiveDataSize, objectCount);
        }
        MappedUpgradeElement element = new MappedUpgradeElement(this, primitiveDataSize, objectCount);
        mappedElements.add(element);
        return element;
    }

    public MappedElement matchMappedElement(Object o) {
        requirePhase(Phase.SAVING);
        for (MappedUpgradeElement element : mappedElements) {
            if (element.isMappedTo(o)) {
                return element;
            }
        }
        return null;
    }

    /**
     * @return true if one of the saved trees references a custom object, that
     * is an object of a class from an upgraded package
     */
    boolean savesCustomObject(Element[] roots) {
        Map<Object, Object> visited = new IdentityHashMap<Object, Object>();
        for (Element root : roots) {
            if (isCustom(root, visited)) {
                return true;
            }
        }
        return false;
    }

    private boolean isCustom(Object o, Map<Object, Object> visited) {
        if (o == null || visited.put(o, o) != null) {
            return false;
        }
        if (o instanceof UpgradeElement) {
            for (Object child : ((UpgradeElement) o).getObjects()) {
                if (isCustom(child, visited)) {
                    return true;
                }
            }
            return false;
        }
        Class<?> c = o.getClass();
        while (c.isArray()) {
            c = c.getComponentType();
        }
        if (!c.isPrimitive() && c.getPackage() != null
                && customPackages.contains(c.getPackage().getName())) {
            return true;
        }
        if (o instanceof Object[]) {
            for (Object child : (Object[]) o) {
                if (isCustom(child, visited)) {
                    return true;
                }
            }
        }
        return false;
    }
}
