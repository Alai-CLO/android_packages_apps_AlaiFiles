package org.lunaris.files.provider.remote;

import org.lunaris.files.provider.common.ParcelableFileTime;
import org.lunaris.files.provider.common.ParcelablePosixFileMode;
import org.lunaris.files.provider.common.PosixGroup;
import org.lunaris.files.provider.common.PosixUser;
import org.lunaris.files.provider.remote.ParcelableException;
import org.lunaris.files.provider.remote.ParcelableObject;

interface IRemotePosixFileAttributeView {
    ParcelableObject readAttributes(out ParcelableException exception);

    void setTimes(
        in ParcelableFileTime lastModifiedTime,
        in ParcelableFileTime lastAccessTime,
        in ParcelableFileTime createTime,
        out ParcelableException exception
    );

    void setOwner(in PosixUser owner, out ParcelableException exception);

    void setGroup(in PosixGroup group, out ParcelableException exception);

    void setMode(in ParcelablePosixFileMode mode, out ParcelableException exception);

    void setSeLinuxContext(in ParcelableObject context, out ParcelableException exception);

    void restoreSeLinuxContext(out ParcelableException exception);
}
