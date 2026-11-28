# USB Droid Controller

Android-to-Android ADB-over-USB starter app.

## Devices
- Controller: Vivo V2419 / Android 16 (must support USB Host / OTG)
- Target: Samsung Galaxy J7 Pro (must expose ADB over USB and have USB debugging enabled)

## Build with GitHub Actions
1. Create a new GitHub repository.
2. Upload/push the contents of this folder to the repository root.
3. Open **Actions** and run **Build USB Droid Controller APK** (or push to `main`).
4. Open the completed workflow run.
5. Download the `usb-droid-controller-debug` artifact and extract the APK.

## Connect
1. On the Samsung, enable Developer options and USB debugging.
2. Use a data-capable USB cable and OTG adapter with the Vivo as USB host.
3. Open the app on Vivo and tap **Pindai perangkat USB**.
4. Select the ADB device and grant Android's USB permission.
5. On Samsung, approve **Allow USB debugging?** and optionally trust this computer/host key.
6. Use Info, Home, Back, Recent Apps or Lock screen.

## Current scope
This starter provides USB ADB discovery, USB permission request, ADB connection, device information and basic navigation key events. It does **not** yet include live video mirroring, touch-coordinate streaming, audio, or a file-browser UI. Those require a separate screen-streaming/control layer (for example, a compatible scrcpy server/client integration) and hardware testing.

Use only with devices you own or are authorized to administer. ADB commands can change device state. The target's explicit USB debugging authorization is required.
# usbcontrol
# usbcontrol
