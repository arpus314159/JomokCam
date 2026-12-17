package org.lineageos.aperture.utils

import androidx.exifinterface.media.ExifInterface
import org.lineageos.aperture.RustCore
import org.lineageos.aperture.models.Rotation
import org.lineageos.aperture.models.Transform
import java.io.InputStream

class ExifUtils {
    companion object {
        private fun getOrientation(inputStream: InputStream): Int {
            inputStream.mark(Int.MAX_VALUE)
            val orientation =
                ExifInterface(inputStream).getAttributeInt(ExifInterface.TAG_ORIENTATION, 0)
            inputStream.reset()
            return orientation
        }

        private fun orientationToTransform(exifOrientation: Int): Transform {
            val result = RustCore.safeExifTransform(exifOrientation)
            val rotation = when (result[0]) {
                90 -> Rotation.ROTATION_90
                180 -> Rotation.ROTATION_180
                270 -> Rotation.ROTATION_270
                else -> Rotation.ROTATION_0
            }
            val flip = result[1] == 1
            return Transform(rotation, flip)
        }

        fun getTransform(inputStream: InputStream): Transform {
            return orientationToTransform(getOrientation(inputStream))
        }
    }
}
