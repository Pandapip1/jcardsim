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
import org.globalplatform.upgrade.Element;

/**
 * Element of an upgrade session. Primitive data and object references are
 * kept apart, so that one can never be read as the other.
 */
class UpgradeElement implements Element {
    final UpgradeSession session;
    private final byte[] primitives;
    private final Object[] objects;
    private short primitivesWritten;
    private short objectsWritten;
    private short primitivesRead;
    private short objectsRead;

    UpgradeElement(UpgradeSession session, short primitiveDataSize, short objectCount) {
        this.session = session;
        this.primitives = new byte[primitiveDataSize];
        this.objects = new Object[objectCount];
    }

    Object[] getObjects() {
        return objects;
    }

    private void writePrimitive(short value, short size) {
        session.requirePhase(UpgradeSession.Phase.SAVING);
        if (primitivesWritten + size > primitives.length) {
            ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
        }
        for (short i = (short) (size - 1); i >= 0; i--) {
            primitives[primitivesWritten + i] = (byte) value;
            value >>= 8;
        }
        primitivesWritten += size;
    }

    private short readPrimitive(short size) {
        session.requirePhase(UpgradeSession.Phase.RESTORE);
        if (primitivesRead + size > primitivesWritten) {
            ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
        }
        short value = 0;
        for (short i = 0; i < size; i++) {
            value = (short) ((value << 8) | (primitives[primitivesRead + i] & 0xff));
        }
        primitivesRead += size;
        return value;
    }

    public Element write(boolean z) {
        writePrimitive((short) (z ? 1 : 0), SIZE_BOOLEAN);
        return this;
    }

    public Element write(byte b) {
        writePrimitive(b, SIZE_BYTE);
        return this;
    }

    public Element write(short s) {
        writePrimitive(s, SIZE_SHORT);
        return this;
    }

    public Element write(Object o) {
        session.requirePhase(UpgradeSession.Phase.SAVING);
        if (objectsWritten == objects.length) {
            ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
        }
        objects[objectsWritten++] = o;
        return this;
    }

    public short canWriteBoolean() {
        session.requirePhase(UpgradeSession.Phase.SAVING);
        return (short) ((primitives.length - primitivesWritten) / SIZE_BOOLEAN);
    }

    public short canWriteByte() {
        session.requirePhase(UpgradeSession.Phase.SAVING);
        return (short) ((primitives.length - primitivesWritten) / SIZE_BYTE);
    }

    public short canWriteShort() {
        session.requirePhase(UpgradeSession.Phase.SAVING);
        return (short) ((primitives.length - primitivesWritten) / SIZE_SHORT);
    }

    public short canWriteObject() {
        session.requirePhase(UpgradeSession.Phase.SAVING);
        return (short) (objects.length - objectsWritten);
    }

    public void initRead() {
        session.requirePhase(UpgradeSession.Phase.RESTORE);
        primitivesRead = 0;
        objectsRead = 0;
    }

    public boolean readBoolean() {
        return readPrimitive(SIZE_BOOLEAN) != 0;
    }

    public byte readByte() {
        return (byte) readPrimitive(SIZE_BYTE);
    }

    public short readShort() {
        return readPrimitive(SIZE_SHORT);
    }

    public Object readObject() {
        session.requirePhase(UpgradeSession.Phase.RESTORE);
        if (objectsRead == objectsWritten) {
            ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
        }
        return objects[objectsRead++];
    }

    public short canReadBoolean() {
        session.requirePhase(UpgradeSession.Phase.RESTORE);
        return (short) ((primitivesWritten - primitivesRead) / SIZE_BOOLEAN);
    }

    public short canReadByte() {
        session.requirePhase(UpgradeSession.Phase.RESTORE);
        return (short) ((primitivesWritten - primitivesRead) / SIZE_BYTE);
    }

    public short canReadShort() {
        session.requirePhase(UpgradeSession.Phase.RESTORE);
        return (short) ((primitivesWritten - primitivesRead) / SIZE_SHORT);
    }

    public short canReadObject() {
        session.requirePhase(UpgradeSession.Phase.RESTORE);
        return (short) (objectsWritten - objectsRead);
    }
}
