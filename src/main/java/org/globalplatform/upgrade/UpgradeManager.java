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
package org.globalplatform.upgrade;

import com.licel.jcardsim.base.SimulatorSystem;
import com.licel.jcardsim.base.UpgradeSession;
import javacard.framework.ISO7816;
import javacard.framework.ISOException;

/**
 * Services of the ELF upgrade process, backed by the current simulator.
 */
public final class UpgradeManager {
    private static final Object NON_NULL_REFERENCE = new Object();

    private UpgradeManager() {
    }

    private static UpgradeSession session() {
        UpgradeSession session = SimulatorSystem.instance().getUpgradeSession();
        if (session == null) {
            ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
        }
        return session;
    }

    public static boolean isUpgrading() {
        return SimulatorSystem.instance().getUpgradeSession() != null;
    }

    public static short getPreviousPackageVersion() {
        return session().getPreviousLoadFile().getVersion();
    }

    public static boolean checkPreviousPackageAID(byte[] aid, short offset, byte length) {
        return session().getPreviousLoadFile().getAid().equals(aid, offset, length);
    }

    public static Element createElement(byte type, short primitiveDataSize, short objectCount) {
        return session().createElement(type, primitiveDataSize, objectCount);
    }

    public static MappedElement matchMappedElement(Object o) {
        return session().matchMappedElement(o);
    }

    public static Object nonNullReference() {
        return NON_NULL_REFERENCE;
    }
}
