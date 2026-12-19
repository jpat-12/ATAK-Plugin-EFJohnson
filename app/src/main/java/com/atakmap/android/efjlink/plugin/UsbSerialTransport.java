package com.atakmap.android.efjlink.plugin;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbDeviceConnection;
import android.hardware.usb.UsbManager;
import android.os.Build;

import com.efjlink.core.radio.RadioTransport;
import com.hoho.android.usbserial.driver.UsbSerialDriver;
import com.hoho.android.usbserial.driver.UsbSerialPort;
import com.hoho.android.usbserial.driver.UsbSerialProber;
import com.hoho.android.usbserial.util.SerialInputOutputManager;

import java.io.IOException;
import java.util.List;

/**
 * The real radio: a USB serial adapter (FTDI FT232R recommended) on the tablet's
 * OTG port, wired to the 5112's accessory connector through the EFJ programming
 * cable. 8N1 at the configured speed; the report assumes 9600, unconfirmed.
 *
 * <p>Not yet tested against a radio: the byte format the 5112 expects in P25
 * Packet Data mode is the open question in FEASIBILITY_REPORT.md section 7.
 */
final class UsbSerialTransport implements RadioTransport {

    private static final String ACTION_PERMISSION = "com.atakmap.android.efjlink.USB_PERMISSION";
    private static final int WRITE_TIMEOUT_MILLIS = 2000;

    private final Context context;
    private final UsbManager usb;
    private final int baudRate;

    private Listener listener;
    private volatile State state = State.DISCONNECTED;
    private String description = "USB serial";
    private UsbSerialDriver driver;
    private UsbSerialPort port;
    private SerialInputOutputManager io;
    private boolean receiverRegistered;

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent intent) {
            final String action = intent.getAction();
            if (ACTION_PERMISSION.equals(action)) {
                if (intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false) && driver != null) {
                    connect(driver);
                } else {
                    setState(State.ERROR, "USB permission was refused");
                }
            } else if (UsbManager.ACTION_USB_DEVICE_DETACHED.equals(action)) {
                final UsbDevice gone = intent.getParcelableExtra(UsbManager.EXTRA_DEVICE);
                if (driver != null && gone != null && gone.getDeviceId() == driver.getDevice().getDeviceId()) {
                    disconnectPort();
                    setState(State.DISCONNECTED, "USB adapter unplugged");
                }
            }
        }
    };

    UsbSerialTransport(Context context, int baudRate) {
        this.context = context.getApplicationContext();
        this.usb = (UsbManager) this.context.getSystemService(Context.USB_SERVICE);
        this.baudRate = baudRate;
    }

    @Override
    public synchronized void open(Listener l) {
        listener = l;
        registerReceiver();
        setState(State.CONNECTING, "Looking for a USB serial adapter");
        if (usb == null) {
            setState(State.ERROR, "This device has no USB host support");
            return;
        }
        final List<UsbSerialDriver> drivers = UsbSerialProber.getDefaultProber().findAllDrivers(usb);
        if (drivers.isEmpty()) {
            setState(State.ERROR, "No USB serial adapter found. Check the OTG cable and adapter.");
            return;
        }
        driver = drivers.get(0);
        if (usb.hasPermission(driver.getDevice())) {
            connect(driver);
        } else {
            setState(State.CONNECTING, "Waiting for USB permission");
            final int flags = Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0;
            final Intent intent = new Intent(ACTION_PERMISSION).setPackage(context.getPackageName());
            usb.requestPermission(driver.getDevice(), PendingIntent.getBroadcast(context, 0, intent, flags));
        }
    }

    private synchronized void connect(UsbSerialDriver d) {
        final UsbDeviceConnection connection = usb.openDevice(d.getDevice());
        if (connection == null) {
            setState(State.ERROR, "Could not open the USB adapter");
            return;
        }
        try {
            port = d.getPorts().get(0);
            port.open(connection);
            port.setParameters(baudRate, 8, UsbSerialPort.STOPBITS_1, UsbSerialPort.PARITY_NONE);
            try {
                port.setDTR(true);
                port.setRTS(true);
            } catch (UnsupportedOperationException ignored) {
                // Some adapters have no modem-control lines; the radio may not need them.
            }
            io = new SerialInputOutputManager(port, new SerialInputOutputManager.Listener() {
                @Override
                public void onNewData(byte[] data) {
                    final Listener l = listener;
                    if (l != null) {
                        l.onBytes(data, 0, data.length);
                    }
                }

                @Override
                public void onRunError(Exception e) {
                    disconnectPort();
                    setState(State.ERROR, "Serial port stopped: " + e.getMessage());
                }
            });
            io.start();
            description = d.getClass().getSimpleName().replace("SerialDriver", "") + " at " + baudRate + " baud";
            setState(State.CONNECTED, description);
        } catch (IOException e) {
            disconnectPort();
            setState(State.ERROR, "Could not set up the serial port: " + e.getMessage());
        }
    }

    @Override
    public boolean write(byte[] data) {
        final UsbSerialPort p;
        synchronized (this) {
            p = port;
        }
        if (state != State.CONNECTED || p == null) {
            return false;
        }
        try {
            p.write(data, WRITE_TIMEOUT_MILLIS);
            return true;
        } catch (IOException e) {
            setState(State.ERROR, "Write failed: " + e.getMessage());
            return false;
        }
    }

    @Override
    public synchronized void close() {
        disconnectPort();
        if (receiverRegistered) {
            try {
                context.unregisterReceiver(receiver);
            } catch (IllegalArgumentException ignored) {
                // Already unregistered.
            }
            receiverRegistered = false;
        }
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

    private synchronized void disconnectPort() {
        if (io != null) {
            io.stop();
            io = null;
        }
        if (port != null) {
            try {
                port.close();
            } catch (IOException ignored) {
                // Closing a port that already failed; nothing more to do.
            }
            port = null;
        }
    }

    private void registerReceiver() {
        if (receiverRegistered) {
            return;
        }
        final IntentFilter filter = new IntentFilter(ACTION_PERMISSION);
        filter.addAction(UsbManager.ACTION_USB_DEVICE_DETACHED);
        if (Build.VERSION.SDK_INT >= 33) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            context.registerReceiver(receiver, filter);
        }
        receiverRegistered = true;
    }

    private void setState(State s, String detail) {
        state = s;
        final Listener l = listener;
        if (l != null) {
            l.onStateChanged(s, detail);
        }
    }
}
