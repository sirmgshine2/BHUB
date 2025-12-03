package com.bhubx2.burmahub2;

import android.util.Log;

import java.io.IOException;
import java.io.InputStream;

public class ClosableInputStream extends InputStream {
    private final InputStream wrappedStream;
    private volatile boolean isClosed = false;

    public ClosableInputStream(InputStream wrappedStream) {
        this.wrappedStream = wrappedStream;
    }

    @Override
    public synchronized int read() throws IOException {
        if (isClosed) throw new IOException("Stream closed due to cancellation");
        return wrappedStream.read();
    }

    @Override
    public synchronized int read(byte[] b, int off, int len) throws IOException {
        if (isClosed) throw new IOException("Stream closed due to cancellation");
        return wrappedStream.read(b, off, len);
    }

    @Override
    public void close() throws IOException {
        if (!isClosed) {
            Log.d("ClosableInputStream", "Stream closed");
            isClosed = true;
            wrappedStream.close();
        }
    }

}
