package org.lunaris.files.provider.remote;

import org.lunaris.files.provider.remote.IRemoteFileSystem;
import org.lunaris.files.provider.remote.IRemoteFileSystemProvider;
import org.lunaris.files.provider.remote.IRemotePosixFileAttributeView;
import org.lunaris.files.provider.remote.IRemotePosixFileStore;
import org.lunaris.files.provider.remote.ParcelableObject;

interface IRemoteFileService {
    IRemoteFileSystemProvider getRemoteFileSystemProviderInterface(String scheme);

    IRemoteFileSystem getRemoteFileSystemInterface(in ParcelableObject fileSystem);

    IRemotePosixFileStore getRemotePosixFileStoreInterface(in ParcelableObject fileStore);

    IRemotePosixFileAttributeView getRemotePosixFileAttributeViewInterface(
        in ParcelableObject attributeView
    );
}
