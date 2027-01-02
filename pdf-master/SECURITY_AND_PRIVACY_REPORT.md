# Security and privacy report

Date: 2 January 2027. Based on the source code and the merged manifest of the debug build.

## What leaves the device

Only traffic of Google AdMob and its consent form. No document, picture, recognized text, file name or password is sent
anywhere by the app's own code: it contains no network client.

The claim "collects no data" would be **wrong** as soon as ads are active. AdMob collects the IP address, approximate location,
device and advertising identifiers, and interaction data. The Data safety form in Play Console has to declare this.

## Permissions in the merged manifest

| Permission | Source | Purpose |
|---|---|---|
| INTERNET, ACCESS_NETWORK_STATE | App, AdMob | Ads and consent |
| CAMERA | App | Scanner; asked for when it is opened |
| AD_ID, ACCESS_ADSERVICES_AD_ID / ATTRIBUTION / TOPICS | AdMob | Ads |
| WAKE_LOCK | WorkManager | Long jobs |
| FOREGROUND_SERVICE, FOREGROUND_SERVICE_DATA_SYNC | App | Long jobs finish after the app was left. Needs a declaration in Play Console |
| POST_NOTIFICATIONS | App | Asked once, while a long job is running. Notifications name the tool, never the document |
| DYNAMIC_RECEIVER_NOT_EXPORTED | AndroidX | Internal, signature level |

No storage, photo, location, contacts or microphone permission. Files are chosen with the system picker.

## Protection of documents

| Topic | Implementation |
|---|---|
| Originals | Opened read-only. Results are new files; existing names are never overwritten |
| Results | Written to a temporary file, reopened and checked, then moved into place |
| Storage | App-private. Android backup is off (`allowBackup=false` and extraction rules) |
| Temporary files | Removed after a job ends, fails or is canceled, and when the app starts |
| Sharing | A FileProvider that exposes only the result folder and a share folder, with temporary read permission |
| Files from other apps | Only `content://` links are accepted, so another app cannot point PDF Master at its own private files |
| Broken or hostile PDFs | Parsed only by PDFium and PDFBox inside the app's sandbox. No external commands. PDF JavaScript never runs |
| Links in documents | Nothing opens by itself. Only web, email and phone addresses can leave the app, after a question that names the real host or recipient. Disguised addresses carry a warning. Scripts, programs, other files, form submission and every other scheme are refused |
| Forms | Scripts never run and nothing is submitted. At most 5,000 fields and 2,000 choices for each are read. Every value is checked against the rules of the field |
| Printing | Goes through Android's print service. The pages for it lie in the private cache and are deleted when the print window is done. Documents whose author forbids printing need the owner password |
| Passwords | In memory only, never written to disk or logs |
| Copies of protected documents | Every PDF made from a protected document is encrypted again with the same password and restrictions. If the password is no longer known, the job fails instead of writing an open copy. Pictures and text files can't be protected, and the app says so before saving |
| Unfinished projects | Keep protected documents in their protected form. Decrypted working copies lie in the private cache and are removed at the next start |
| Unknown passwords | Never guessed or bypassed |
| Encryption | AES-256. Every protected file is reopened to check that it needs the password and that the restrictions are present |
| Restrictions | Documents that forbid an action need the owner password for it |
| Logs | The app writes error codes and class names only. Lower log levels are removed from release builds |
| Network | Clear-text traffic is blocked |

Permission restrictions in a PDF are honored by cooperative software only. The app says so on its protection screen.

## Ads

* Consent is checked through Google's UMP form before any ad request.
* No ads in the viewer, editor, scanner, tools or progress screens.
* Debug builds contain only Google's public sample ad IDs. Release builds take their IDs from an untracked file. Without them a
  release shows no ads.

* The ads SDK brings Google's measurement base libraries. Their start is delayed in the manifest until the SDK is started after consent.

## Secrets

`keystore.properties`, `*.jks` and `*.keystore` are ignored by Git. No key, password or production ad ID is in the repository.

## Open points

* No external security review or fuzzing was done.
* Tests use invented documents only.
* The privacy policy needs a public web address and a contact address from the owner. The text is in
  `app/src/main/assets/privacy_policy.txt`.
