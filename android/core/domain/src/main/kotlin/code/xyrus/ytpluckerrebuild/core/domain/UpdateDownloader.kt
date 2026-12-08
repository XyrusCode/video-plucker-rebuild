package code.xyrus.ytpluckerrebuild.core.domain

/** Starts the platform update download for the latest release. */
interface UpdateDownloader {
    /** Downloads the APK for the latest available release. Returns the asset/file name on success. */
    suspend fun downloadLatest(): Result<String>
}
