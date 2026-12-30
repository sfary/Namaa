# Privacy policy and Google Play Console

## Where the policy lives
| Copy | Location |
|------|----------|
| Source text (English) | `app/src/main/res/values/strings_privacy.xml` |
| Source text (Arabic) | `app/src/main/res/values-ar/strings_privacy.xml` |
| In the app (offline) | Settings → Privacy policy, and Settings → About Tadbeer Life → Privacy policy |
| Public web page | https://sfary.github.io/Namaa/privacy-policy/ (English and Arabic on one page) |

The web page is generated from the same strings by `scripts/build_privacy_site.py` and published by
`.github/workflows/pages.yml` (to the `gh-pages` branch, which GitHub Pages serves) whenever the text changes, so the app and the web page cannot drift apart.
The Android CI also runs the generator and fails if the two languages do not have the same sections.

To change the policy: edit both `strings_privacy.xml` files, update `privacy_last_updated` in both, and push to `main`.

## Google Play requirements and how Tadbeer Life meets them
| Requirement | Tadbeer Life |
|-------------|-------|
| Public, active URL (not a PDF, no sign-in, not geofenced) | GitHub Pages URL above (the repository is public) |
| Linked in Play Console | Paste the URL in **App content → Privacy policy** |
| Available inside the app | Settings → Privacy policy (works offline) |
| Names the app and the developer | Tadbeer Life; Mohammed Ali Hamad (independent developer) |
| Contact for privacy questions | GitHub issues link, and the developer email shown on the Play listing |
| Data accessed, collected, used and shared | Sections 1–7 |
| Security practices | Section 3 |
| Retention and deletion | Section 8 |
| Matches the Data safety form | See the answers below |

Publish from a **personal** developer account. Make sure the developer name on the Play listing matches the policy (Mohammed Ali Hamad),
and set a developer contact email in Play Console: the policy points to it.

## Suggested Data safety answers
Google counts data as "collected" only when it is sent off the device. Tadbeer Life has no internet permission and
sends nothing, so:

| Question | Answer |
|----------|--------|
| Does your app collect or share any of the required user data types? | **No** |
| Is all of the user data collected by your app encrypted in transit? | Not asked once the answer above is No |
| Do you provide a way for users to request that their data be deleted? | Not asked; there are no accounts. (Users delete data in the app or by uninstalling.) |

Resulting store label: **"No data collected"** and **"No data shared with third parties"**.

Files the user exports or backs up to a location of their choice are a user-initiated transfer, not collection
by the app. Opening the online policy hands a link to the user's browser; the app makes no connection.

## Other App content declarations
| Declaration | Answer |
|-------------|--------|
| Ads | The app does not contain ads |
| App access | All functionality is available without special access (no login) |
| Target audience | 18 and over (or 13+); the app is not designed for children |
| Religious content | Adhkar texts from Hisn al-Muslim, shown offline; review the texts in `docs/adhkar/ADHKAR-TEXTS.md` before publishing |
| Content rating | Complete the questionnaire: no user-generated content shared, no violence, no gambling |
| Financial features | Personal budgeting, expense and subscription tracking only; no banking, loans or payments |
| Health apps declaration | The app has **medication reminders and home stock only** (no measurements, conditions or health records, nothing leaves the device). In the Health apps declaration, pick the category Play Console offers for medication reminders (shown in the form as something like *Medication and treatment management*). This is a declaration, not an approval, and the Data safety answer stays "No data collected". |
| Government app | No |
| Foreground service permissions | Not required: no foreground service types are declared (WorkManager adds the generic permission only) |
| Exact alarms | Tadbeer Life uses `SCHEDULE_EXACT_ALARM` (user-granted, not `USE_EXACT_ALARM`) for calendar and task reminders. No declaration form is needed; on Android 14+ the user is asked to allow it in Settings → Notifications. |

## Permissions in the release build
POST_NOTIFICATIONS, SCHEDULE_EXACT_ALARM, RECEIVE_BOOT_COMPLETED, USE_BIOMETRIC, USE_FINGERPRINT (added by
androidx.biometric), VIBRATE, WAKE_LOCK and FOREGROUND_SERVICE (added by WorkManager). No INTERNET,
no ACCESS_NETWORK_STATE. Each is explained in section 4 of the policy.
