package com.efjlink.takx;

import com.efjlink.core.radio.RadioTransport;
import com.fazecast.jSerialComm.SerialPort;
import com.fazecast.jSerialComm.SerialPortInvalidPortException;

/**
 * The real radio on a desktop: a serial port or USB serial adapter wired to the
 * 5112's accessory connector through the EFJ programming cable, 8N1.
 *
 * <p>Not yet tested against a radio, for the same reason as the ATAK plugin's
 * USB transport: the byte format the 5112 uses is not confirmed.
 */
final class SerialPortTransport implements RadioTransport {

    private static final int READ_TIMEOUT_MILLIS = 250;
    private static final int WRITE_TIMEOUT_MILLIS = 2000;

    private final String portName;
    private final int baudRate;
    private volatile Listener listener;
    private volatile State state = State.DISCONNECTED;
    private volatile SerialPort port;
    private volatile String description = "Serial port";

    /** @param portName system name such as COM5 or /dev/ttyUSB0, or "" for the first USB serial port */
    SerialPortTransport(String portName, int baudRate) {
        this.portName = portName;
        this.baudRate = baudRate;
    }

    @Override
    public synchronized void open(Listener l) {
        listener = l;
        final SerialPort p = find();
        if (p == null) {
            setState(State.ERROR, portName.isEmpty()
                    ? "No USB serial adapter found. Check the cable, or choose a port."
                    : "There is no serial port " + portName);
            return;
        }
        setState(State.CONNECTING, "Opening " + p.getSystemPortName());
        p.setComPortParameters(baudRate, 8, SerialPort.ONE_STOP_BIT, SerialPort.NO_PARITY);
        p.setFlowControl(SerialPort.FLOW_CONTROL_DISABLED);
        p.setComPortTimeouts(SerialPort.TIMEOUT_READ_SEMI_BLOCKING | SerialPort.TIMEOUT_WRITE_BLOCKING,
                READ_TIMEOUT_MILLIS, WRITE_TIMEOUT_MILLIS);
        if (!p.openPort()) {
            setState(State.ERROR, "Could not open " + p.getSystemPortName() + ". Another program may be using it.");
            return;
        }
        port = p;
        description = p.getSystemPortName() + " at " + baudRate + " baud";
        setState(State.CONNECTED, description);
        final Thread reader = new Thread(() -> read(p), "efjlink-serial");
        reader.setDaemon(true);
        reader.start();
    }

    private SerialPort find() {
        if (!portName.isEmpty()) {
            try {
                return SerialPort.getCommPort(portName);
            } catch (SerialPortInvalidPortException e) {
                return null;
            }
        }
        for (SerialPort p : SerialPort.getCommPorts()) {
            if (p.getVendorID() > 0) { // only USB adapters report a vendor id
                return p;
            }
        }
        return null;
    }

    private void read(SerialPort p) {
        final byte[] buf = new byte[1024];
        while (port == p) {
            final int n = p.readBytes(buf, buf.length);
            final Listener l = listener;
            if (n > 0 && l != null) {
                l.onBytes(buf, 0, n);
            } else if (n < 0 && port == p) {
                closePort();
                setState(State.ERROR, "The serial port stopped. Was the adapter unplugged?");
            }
        }
    }

    @Override
    public boolean write(byte[] data) {
        final SerialPort p = port;
        if (p == null || state != State.CONNECTED) {
            return false;
        }
        if (p.writeBytes(data, data.length) != data.length) {
            closePort();
            setState(State.ERROR, "Writing to the serial port failed");
            return false;
        }
        return true;
    }

    @Override
    public void close() {
        closePort();
        setState(State.DISCONNECTED, "Closed");
        listener = null;
    }

    @Override
    public State state() {
        return state;
    }

    @Override
    public String describe() {
        return description;
    }

    private void closePort() {
        final SerialPort p = port;
        port = null;
        if (p != null) {
            p.closePort();
        }
    }

    private void setState(State s, String detail) {
        state = s;
        final Listener l = listener;
        if (l != null) {
            l.onStateChanged(s, detail);
        }
    }
}
