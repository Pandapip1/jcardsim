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

/**
 * Saved state of a custom object during an ELF upgrade
 * (GlobalPlatform Card Specification Amendment H).
 */
public interface Element {
    byte TYPE_SIMPLE = 1;
    byte TYPE_MAPPED = 2;
    short SIZE_BOOLEAN = 1;
    short SIZE_BYTE = 1;
    short SIZE_SHORT = 2;

    Element write(boolean z);

    Element write(byte b);

    Element write(short s);

    Element write(Object o);

    short canWriteBoolean();

    short canWriteByte();

    short canWriteShort();

    short canWriteObject();

    void initRead();

    boolean readBoolean();

    byte readByte();

    short readShort();

    Object readObject();

    short canReadBoolean();

    short canReadByte();

    short canReadShort();

    short canReadObject();
}
