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

import org.globalplatform.upgrade.Element;
import org.globalplatform.upgrade.MappedElement;

/**
 * Element of an upgrade session which can be mapped to a custom object.
 * The mappings are reset between the Saving Phase and the Restore Phase.
 */
final class MappedUpgradeElement extends UpgradeElement implements MappedElement {
    private Object mappedObject;

    MappedUpgradeElement(UpgradeSession session, short primitiveDataSize, short objectCount) {
        super(session, primitiveDataSize, objectCount);
    }

    boolean isMappedTo(Object o) {
        return mappedObject == o;
    }

    void resetMapping() {
        mappedObject = null;
    }

    public Object getMappedObject() {
        session.requirePhase(UpgradeSession.Phase.RESTORE);
        return mappedObject;
    }

    public Element setMappedObject(Object o) {
        mappedObject = o;
        return this;
    }
}
