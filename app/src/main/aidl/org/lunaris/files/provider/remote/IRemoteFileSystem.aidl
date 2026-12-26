package org.lunaris.files.provider.remote;

import org.lunaris.files.provider.remote.ParcelableException;

interface IRemoteFileSystem {
    void close(out ParcelableException exception);
}
