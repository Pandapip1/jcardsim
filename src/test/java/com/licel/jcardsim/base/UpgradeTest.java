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

import com.licel.jcardsim.utils.AIDUtil;
import com.licel.jcardsim.utils.ByteUtil;
import javacard.framework.*;
import junit.framework.TestCase;
import org.globalplatform.upgrade.Element;
import org.globalplatform.upgrade.MappedElement;
import org.globalplatform.upgrade.OnUpgradeListener;
import org.globalplatform.upgrade.UpgradeManager;

import java.util.Arrays;

public class UpgradeTest extends TestCase {
    private static final byte CLA = (byte) 0x80;
    private static final byte INS_GET = 0;
    private static final byte INS_INCREMENT = 1;
    private static final byte[] PIN = {1, 2, 3, 4};
    private static final byte PIN_TRIES = 3;

    private static final AID AID_0 = AIDUtil.create("d0000cafe00001");
    private static final AID AID_1 = AIDUtil.create("d0000cafe00002");

    private static boolean upgradingInInstall;
    private static boolean failOnSave;
    private static boolean failOnRestore;
    private static boolean saveCustomObject;
    private static OwnerPIN restoredPin;
    private static int consolidated;

    private static final class Counter {
        short value;
    }

    /** First version: a counter in a custom object, a data array and a PIN. */
    public static class AppletV1 extends Applet implements OnUpgradeListener {
        Counter counter = new Counter();
        byte[] data = new byte[]{0x11, 0x22};
        OwnerPIN pin = new OwnerPIN(PIN_TRIES, (byte) PIN.length);

        @SuppressWarnings("unused")
        public static void install(byte[] bArray, short bOffset, byte bLength) {
            upgradingInInstall = UpgradeManager.isUpgrading();
            AppletV1 applet = new AppletV1();
            applet.pin.update(PIN, (short) 0, (byte) PIN.length);
            applet.register();
        }

        @Override
        public void process(APDU apdu) throws ISOException {
            if (selectingApplet()) {
                return;
            }
            byte[] buffer = apdu.getBuffer();
            switch (buffer[ISO7816.OFFSET_INS]) {
                case INS_GET:
                    Util.setShort(buffer, (short) 0, counter.value);
                    buffer[2] = pin.getTriesRemaining();
                    Util.arrayCopyNonAtomic(data, (short) 0, buffer, (short) 3, (short) data.length);
                    apdu.setOutgoingAndSend((short) 0, (short) (3 + data.length));
                    return;
                case INS_INCREMENT:
                    counter.value++;
                    pin.check(new byte[]{0, 0, 0, 0}, (short) 0, (byte) PIN.length);
                    return;
                default:
                    ISOException.throwIt(ISO7816.SW_INS_NOT_SUPPORTED);
            }
        }

        public Element onSave() {
            if (failOnSave) {
                ISOException.throwIt(ISO7816.SW_UNKNOWN);
            }
            if (saveCustomObject) {
                return UpgradeManager.createElement(Element.TYPE_SIMPLE, (short) 0, (short) 1)
                        .write(counter);
            }
            Element c = UpgradeManager.createElement(Element.TYPE_SIMPLE, Element.SIZE_SHORT, (short) 0)
                    .write(counter.value);
            return UpgradeManager.createElement(Element.TYPE_SIMPLE, (short) 0, (short) 3)
                    .write(c).write(data).write(pin);
        }

        public void onCleanup() {
        }

        public void onRestore(Element root) {
            root.initRead();
            Element c = (Element) root.readObject();
            data = (byte[]) root.readObject();
            pin = (OwnerPIN) root.readObject();
            c.initRead();
            counter = new Counter();
            counter.value = c.readShort();
        }

        public void onConsolidate() {
        }
    }

    /** Second version: restores the state saved by the first version. */
    public static class AppletV2 extends AppletV1 {
        @SuppressWarnings("unused")
        public static void install(byte[] bArray, short bOffset, byte bLength) {
            upgradingInInstall = UpgradeManager.isUpgrading();
            new AppletV2().register(bArray, (short) (bOffset + 1), bArray[bOffset]);
        }

        @Override
        public void onRestore(Element root) {
            if (failOnRestore) {
                ISOException.throwIt(ISO7816.SW_UNKNOWN);
            }
            super.onRestore(root);
            restoredPin = pin;
        }

        @Override
        public void onConsolidate() {
            consolidated++;
        }
    }

    /** A version without the second application module. */
    public static class OtherApplet extends Applet {
        @SuppressWarnings("unused")
        public static void install(byte[] bArray, short bOffset, byte bLength) {
            new OtherApplet().register();
        }

        @Override
        public void process(APDU apdu) throws ISOException {
        }
    }

    public UpgradeTest(String name) {
        super(name);
    }

    @Override
    protected void setUp() {
        upgradingInInstall = false;
        failOnSave = false;
        failOnRestore = false;
        saveCustomObject = false;
        restoredPin = null;
        consolidated = 0;
    }

    private static byte[] get(Simulator simulator, AID aid) {
        assertTrue(simulator.selectApplet(aid));
        return simulator.transmitCommand(new byte[]{CLA, INS_GET, 0, 0});
    }

    private static Simulator prepare() {
        Simulator simulator = new Simulator();
        simulator.installApplet(AID_0, AppletV1.class);
        assertFalse(upgradingInInstall);
        assertTrue(simulator.selectApplet(AID_0));
        simulator.transmitCommand(new byte[]{CLA, INS_INCREMENT, 0, 0});
        simulator.transmitCommand(new byte[]{CLA, INS_INCREMENT, 0, 0});
        return simulator;
    }

    private static final String STATE_AFTER_PREPARE = "[0, 2, 1, 17, 34, -112, 0]";

    public void testUpgradeKeepsState() {
        Simulator simulator = prepare();
        assertEquals(STATE_AFTER_PREPARE, Arrays.toString(get(simulator, AID_0)));

        simulator.upgradeApplet(AID_0, AppletV2.class);

        assertTrue(upgradingInInstall);
        assertEquals(1, consolidated);
        assertNotNull(restoredPin);
        assertEquals(STATE_AFTER_PREPARE, Arrays.toString(get(simulator, AID_0)));
        assertTrue(restoredPin.check(PIN, (short) 0, (byte) PIN.length));
    }

    public void testUpgradeAbortsWhenOnSaveFails() {
        Simulator simulator = prepare();
        failOnSave = true;
        try {
            simulator.upgradeApplet(AID_0, AppletV2.class);
            fail("upgrade did not abort");
        } catch (IllegalStateException expected) {
        }
        assertEquals(0, consolidated);
        assertEquals(STATE_AFTER_PREPARE, Arrays.toString(get(simulator, AID_0)));
    }

    public void testUpgradeAbortsOnCustomObject() {
        Simulator simulator = prepare();
        saveCustomObject = true;
        try {
            simulator.upgradeApplet(AID_0, AppletV2.class);
            fail("upgrade did not abort");
        } catch (IllegalStateException expected) {
        }
        assertEquals(0, consolidated);
        assertEquals(STATE_AFTER_PREPARE, Arrays.toString(get(simulator, AID_0)));
    }

    public void testFailedRestoreRecoversOldVersion() {
        Simulator simulator = prepare();
        failOnRestore = true;
        try {
            simulator.upgradeApplet(AID_0, AppletV2.class);
            fail("upgrade did not fail");
        } catch (IllegalStateException expected) {
        }
        assertNull(restoredPin);
        assertEquals(STATE_AFTER_PREPARE, Arrays.toString(get(simulator, AID_0)));
    }

    public void testUpgradeNeedsSameModules() {
        SimulatorRuntime runtime = new SimulatorRuntime();
        Simulator simulator = new Simulator(runtime);
        AID loadFileAID = AIDUtil.create("d0000cafe0");
        AID moduleAID = AIDUtil.create("d0000cafe000");
        runtime.loadLoadFile(new LoadFile(loadFileAID, moduleAID, AppletV1.class));
        runtime.installApplet(loadFileAID, moduleAID, AID_1, new byte[0], (short) 0, (byte) 0);
        try {
            runtime.upgradeLoadFile(loadFileAID,
                    new LoadFile(loadFileAID, AIDUtil.create("d0000cafe001"), OtherApplet.class));
            fail("upgrade without the module did not fail");
        } catch (IllegalArgumentException expected) {
        }
        assertEquals(ISO7816.SW_NO_ERROR, ByteUtil.getSW(get(simulator, AID_1)));
    }

    public void testUpgradeApiOutsideSession() {
        new Simulator();
        assertFalse(UpgradeManager.isUpgrading());
        try {
            UpgradeManager.createElement(Element.TYPE_SIMPLE, (short) 1, (short) 1);
            fail("createElement outside an upgrade session");
        } catch (ISOException e) {
            assertEquals(ISO7816.SW_CONDITIONS_NOT_SATISFIED, e.getReason());
        }
        try {
            UpgradeManager.getPreviousPackageVersion();
            fail("getPreviousPackageVersion outside an upgrade session");
        } catch (ISOException e) {
            assertEquals(ISO7816.SW_CONDITIONS_NOT_SATISFIED, e.getReason());
        }
        assertSame(UpgradeManager.nonNullReference(), UpgradeManager.nonNullReference());
    }

    /** Checks the Element rules during the Saving Phase. */
    public static class ElementRulesApplet extends AppletV1 {
        static byte[] savedData;
        static MappedElement mapped;
        static boolean writeOverflowRejected;
        static boolean readRejectedWhileSaving;
        static boolean writeRejectedWhileRestoring;
        static boolean restoreOrderKept;

        @SuppressWarnings("unused")
        public static void install(byte[] bArray, short bOffset, byte bLength) {
            new ElementRulesApplet().register();
        }

        @Override
        public Element onSave() {
            Element e = UpgradeManager.createElement(Element.TYPE_SIMPLE, Element.SIZE_SHORT, (short) 1);
            e.write((short) 0x1234).write(data);
            try {
                e.write((byte) 1);
            } catch (ISOException ex) {
                writeOverflowRejected = ex.getReason() == ISO7816.SW_CONDITIONS_NOT_SATISFIED;
            }
            try {
                e.readShort();
            } catch (ISOException ex) {
                readRejectedWhileSaving = ex.getReason() == ISO7816.SW_CONDITIONS_NOT_SATISFIED;
            }
            mapped = (MappedElement) UpgradeManager.createElement(Element.TYPE_MAPPED, (short) 0, (short) 0);
            mapped.setMappedObject(counter);
            assertSame(mapped, UpgradeManager.matchMappedElement(counter));
            savedData = data;
            return e;
        }

        @Override
        public void onRestore(Element root) {
            try {
                root.write((byte) 1);
            } catch (ISOException ex) {
                writeRejectedWhileRestoring = ex.getReason() == ISO7816.SW_CONDITIONS_NOT_SATISFIED;
            }
            root.initRead();
            Object o = root.readObject();
            restoreOrderKept = root.readShort() == 0x1234 && o == savedData && root.canReadObject() == 0
                    && root.canReadShort() == 0;
        }
    }

    public void testElementRules() {
        Simulator simulator = new Simulator();
        simulator.installApplet(AID_0, ElementRulesApplet.class);
        simulator.upgradeApplet(AID_0, ElementRulesApplet.class);
        assertTrue(ElementRulesApplet.writeOverflowRejected);
        assertTrue(ElementRulesApplet.readRejectedWhileSaving);
        assertTrue(ElementRulesApplet.writeRejectedWhileRestoring);
        assertTrue(ElementRulesApplet.restoreOrderKept);
    }
}
