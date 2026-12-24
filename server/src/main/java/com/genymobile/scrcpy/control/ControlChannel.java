package com.genymobile.scrcpy.control;

import com.genymobile.scrcpy.ClientWatchdog;

import android.net.LocalSocket;

import java.io.IOException;

public final class ControlChannel {

    private final ControlMessageReader reader;
    private final DeviceMessageWriter writer;

    public ControlChannel(LocalSocket controlSocket) throws IOException {
        reader = new ControlMessageReader(controlSocket.getInputStream());
        writer = new DeviceMessageWriter(controlSocket.getOutputStream());
    }

    public ControlMessage recv() throws IOException {
        ControlMessage msg = reader.read();
        ClientWatchdog.onMessage();
        return msg;
    }

    public void send(DeviceMessage msg) throws IOException {
        writer.write(msg);
    }
}
