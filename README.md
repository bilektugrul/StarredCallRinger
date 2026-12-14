# Starred Call Ringer

Lets WhatsApp calls from starred contacts ring while Do Not Disturb is on.

Android's Do Not Disturb can allow calls from starred contacts only, but this does not work for WhatsApp. WhatsApp plays its ringtone itself, and under Do Not Disturb the system mutes that playback unless calls are allowed from everyone. Even calls from starred contacts stay silent.

## How it works

- A notification listener watches WhatsApp's incoming call notification (`CallStyle`, call type incoming).
- The caller's number from the notification is looked up in the contacts. If there is no number, the name is used instead.
- If the caller is starred and Do Not Disturb is in priority mode, Do Not Disturb is turned off. WhatsApp's ringtone and vibration, which have already started, become audible.
- Do Not Disturb is turned back on when the call is answered or the call notification goes away, or after 90 seconds at the latest. If Do Not Disturb is changed by hand in the meantime, it is left as it is.

Calls from contacts that are not starred are not touched and stay silent.

## Setup

Open the app and grant the three permissions:

- **Notification access**, to see WhatsApp's call notification. If Android blocks it as a restricted setting, allow it under App info > ⋮ > Allow restricted settings.
- **Do Not Disturb access**, to turn Do Not Disturb off and on again.
- **Contacts**, to check whether the caller is starred.

In the Do Not Disturb settings, allow calls from starred contacts.

## Notes

- The app targets SDK 34 on purpose. Apps targeting Android 15 or newer can no longer turn off Do Not Disturb that the user turned on; they can only manage a mode of their own.
- While a starred contact's call is ringing, Do Not Disturb is fully off, so other notifications can make sound during those seconds.
- If Do Not Disturb was turned on by a schedule, it comes back after the call as manually enabled Do Not Disturb.
- Tested with WhatsApp 2.26.41 on Android 16 (crDroid).

## Debug logging

```
adb shell setprop log.tag.StarredCallRinger DEBUG
adb logcat -s StarredCallRinger
```

With debug logging on, every WhatsApp call notification is logged with all its extras.

## Build

```
./gradlew assembleDebug
```
