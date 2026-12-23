package com.pickledgames.stardewvalleyguide.backup

import android.app.backup.BackupAgent
import android.app.backup.BackupDataInput
import android.app.backup.BackupDataOutput
import android.os.ParcelFileDescriptor

/**
 * Auto Backup only (`fullBackupOnly`, ASV-620): which files travel is set by `res/xml/backup_rules.xml` and
 * `data_extraction_rules.xml`, so the key-value callbacks do nothing. The agent exists for [onRestoreFinished].
 *
 * Android may run it in restricted mode, where the app's own `Application` class is not created: use only `this` as
 * the context here.
 */
class StardewBackupAgent : BackupAgent() {

    override fun onBackup(oldState: ParcelFileDescriptor?, data: BackupDataOutput?, newState: ParcelFileDescriptor?) = Unit

    override fun onRestore(data: BackupDataInput?, appVersionCode: Int, newState: ParcelFileDescriptor?) = Unit

    override fun onRestoreFinished() {
        super.onRestoreFinished()
        RestoreScrub.scrub(this)
    }
}
