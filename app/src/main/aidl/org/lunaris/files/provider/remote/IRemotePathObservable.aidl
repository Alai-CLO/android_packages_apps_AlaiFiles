package org.lunaris.files.provider.remote;

import org.lunaris.files.provider.remote.ParcelableException;
import org.lunaris.files.util.RemoteCallback;

interface IRemotePathObservable {
    void addObserver(in RemoteCallback observer);

    void close(out ParcelableException exception);
}
