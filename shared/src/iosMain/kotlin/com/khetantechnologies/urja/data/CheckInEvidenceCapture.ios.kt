package com.khetantechnologies.urja.data

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.cinterop.ExperimentalForeignApi
import platform.CoreLocation.CLLocation
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.CLLocationManagerDelegateProtocol
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedAlways
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedWhenInUse
import platform.CoreLocation.kCLAuthorizationStatusDenied
import platform.CoreLocation.kCLAuthorizationStatusNotDetermined
import platform.CoreLocation.kCLAuthorizationStatusRestricted
import platform.CoreLocation.kCLLocationAccuracyBest
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSError
import platform.Foundation.NSObject
import platform.UIKit.UIApplication
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.UIKit.UIImagePickerController
import platform.UIKit.UIImagePickerControllerDelegateProtocol
import platform.UIKit.UIImagePickerControllerOriginalImage
import platform.UIKit.UIImagePickerControllerSourceTypeCamera
import platform.UIKit.UINavigationControllerDelegateProtocol
import platform.UIKit.UIViewController
import platform.UIKit.UIGraphicsBeginImageContextWithOptions
import platform.UIKit.UIGraphicsEndImageContext
import platform.UIKit.UIGraphicsGetImageFromCurrentImageContext

@Composable
actual fun rememberCheckInEvidenceCapture(
    onResult: (Result<CheckInEvidence>) -> Unit,
): () -> Unit {
    val capture = remember { IosCheckInEvidenceCapture() }
    return { capture.start(onResult) }
}

private class IosCheckInEvidenceCapture :
    NSObject(),
    CLLocationManagerDelegateProtocol,
    UIImagePickerControllerDelegateProtocol,
    UINavigationControllerDelegateProtocol {
    private var callback: ((Result<CheckInEvidence>) -> Unit)? = null
    private var locationManager: CLLocationManager? = null
    private var location: CLLocation? = null
    private var picker: UIImagePickerController? = null
    private var isAwaitingLocation = false

    fun start(onResult: (Result<CheckInEvidence>) -> Unit) {
        callback = onResult
        location = null
        val manager = CLLocationManager()
        locationManager = manager
        manager.delegate = this
        manager.desiredAccuracy = kCLLocationAccuracyBest

        when (manager.authorizationStatus) {
            kCLAuthorizationStatusAuthorizedAlways,
            kCLAuthorizationStatusAuthorizedWhenInUse -> requestLocation(manager)
            kCLAuthorizationStatusNotDetermined -> manager.requestWhenInUseAuthorization()
            kCLAuthorizationStatusDenied,
            kCLAuthorizationStatusRestricted -> fail("Location permission is required for check-in.")
        }
    }

    override fun locationManagerDidChangeAuthorization(manager: CLLocationManager) {
        when (manager.authorizationStatus) {
            kCLAuthorizationStatusAuthorizedAlways,
            kCLAuthorizationStatusAuthorizedWhenInUse -> requestLocation(manager)
            kCLAuthorizationStatusDenied,
            kCLAuthorizationStatusRestricted -> fail("Location permission is required for check-in.")
        }
    }

    private fun requestLocation(manager: CLLocationManager) {
        if (isAwaitingLocation) return
        isAwaitingLocation = true
        manager.requestLocation()
    }

    override fun locationManager(manager: CLLocationManager, didUpdateLocations: List<*>) {
        isAwaitingLocation = false
        val current = didUpdateLocations.lastOrNull() as? CLLocation
        if (current == null) {
            fail("Could not obtain a current GPS location.")
            return
        }
        location = current
        showCamera()
    }

    override fun locationManager(manager: CLLocationManager, didFailWithError: NSError) {
        isAwaitingLocation = false
        fail("Could not obtain a current GPS location: ${didFailWithError.localizedDescription}")
    }

    private fun showCamera() {
        if (!UIImagePickerController.isSourceTypeAvailable(UIImagePickerControllerSourceTypeCamera)) {
            fail("A device camera is required to submit check-in evidence.")
            return
        }
        val presenter = currentViewController()
        if (presenter == null) {
            fail("Camera is unavailable right now. Please try again.")
            return
        }
        val controller = UIImagePickerController()
        controller.sourceType = UIImagePickerControllerSourceTypeCamera
        controller.delegate = this
        picker = controller
        presenter.presentViewController(controller, true, null)
    }

    @OptIn(ExperimentalForeignApi::class)
    override fun imagePickerController(
        picker: UIImagePickerController,
        didFinishPickingMediaWithInfo: Map<Any?, *>,
    ) {
        picker.dismissViewControllerAnimated(true, completion = null)
        this.picker = null
        val image = didFinishPickingMediaWithInfo[UIImagePickerControllerOriginalImage] as? UIImage
        val current = location
        if (image == null || current == null) {
            fail("A camera photo is required for check-in.")
            return
        }
        val sourceSize = image.size
        val scale = minOf(1.0, 960.0 / maxOf(sourceSize.width, sourceSize.height))
        val targetSize = CGSizeMake(sourceSize.width * scale, sourceSize.height * scale)
        UIGraphicsBeginImageContextWithOptions(targetSize, false, 1.0)
        image.drawInRect(CGRectMake(0.0, 0.0, targetSize.width, targetSize.height))
        val resizedImage = UIGraphicsGetImageFromCurrentImageContext()
        UIGraphicsEndImageContext()
        val jpeg = resizedImage?.let { UIImageJPEGRepresentation(it, 0.55) }
        val base64 = jpeg?.base64EncodedStringWithOptions(0u)
        if (base64.isNullOrBlank()) {
            fail("Unable to encode the venue photo.")
            return
        }
        finish(
            Result.success(
                CheckInEvidence(
                    latitude = current.coordinate.latitude,
                    longitude = current.coordinate.longitude,
                    photoDataUrl = "data:image/jpeg;base64,$base64",
                ),
            ),
        )
    }

    override fun imagePickerControllerDidCancel(picker: UIImagePickerController) {
        picker.dismissViewControllerAnimated(true, completion = null)
        this.picker = null
        fail("Check-in cancelled; a camera photo is required.")
    }

    private fun currentViewController(): UIViewController? {
        var current = UIApplication.sharedApplication.keyWindow?.rootViewController ?: return null
        while (current.presentedViewController != null) {
            current = current.presentedViewController!!
        }
        return current
    }

    private fun fail(message: String) {
        finish(Result.failure(IllegalStateException(message)))
    }

    private fun finish(result: Result<CheckInEvidence>) {
        isAwaitingLocation = false
        callback?.invoke(result)
        callback = null
        locationManager?.delegate = null
        locationManager = null
        location = null
    }
}
