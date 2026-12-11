# FR1.2 and FR1.3 manual test

Tester: [name]  Date: [date]  Device and Android version: [fill in]  App build: [commit hash]

Screenshots go in `evidence/screenshots/fr1/`. Before committing, crop or blur any email address, matric number or name that belongs to a real person (this repository is public). Name each file with the test number, for example `FR1.2-03-code-screen.png`.

## FR1.2 Email verification

| No. | Steps | Expected | Result (pass or fail) | Screenshot |
|---|---|---|---|---|
| 1 | Register with a new UM email and a password | Message says a verification code was sent, in neutral wording | | |
| 2 | Check the inbox (and Junk) | One email arrives within 2 minutes with a 6-digit code | | |
| 3 | Without verifying, try to open Home | Access is blocked, the verify screen shows | | |
| 4 | Enter a wrong code | Clear error, no access | | |
| 5 | Enter the correct code | Access granted, Home opens | | |
| 6 | Register again with the same email | No account is created. The neutral message shows. It does not say the email is registered | | |
| 7 | Register with a non-UM email (for example gmail.com) | Rejected with a clear message | | |

## Password reset

| No. | Steps | Expected | Result | Screenshot |
|---|---|---|---|---|
| 8 | Login screen, Forgot password, enter the UM email | Code sent message | | |
| 9 | Check the inbox | One email with a 6-digit code | | |
| 10 | Enter the code and a new password (8 or more characters) | Password updated, user returns to login | | |
| 11 | Log in with the new password | Works | | |
| 12 | Log in with the old password | Rejected | | |

## FR1.3 Profile

| No. | Steps | Expected | Result | Screenshot |
|---|---|---|---|---|
| 13 | Profile screen of a verified student account | Badge says "Verified UM student" | | |
| 14 | Personal details: set name, faculty, residential area, role Driver, vehicle, plate, fuel, then save | Saved. Reopen the app: values are still there | | |
| 15 | Enter an invalid plate (for example V@B 12) | Field marked as an error, not saved | | |
| 16 | Emergency contact: save a name and phone, reopen | Saved and shown again | | |
| 17 | Open Profile for a user with no completed trips | Rides 0, CO2 0.0, rating "-", tier "No badge yet" with progress text | | |
| 18 | After one completed trip (driver plus passenger) open Profile | Rides 1, CO2 above 0, tier Seedling when CO2 is at least 0.5 kg | | |
| 19 | Switch language to Malay | Profile and tier text are in Malay | | |

## Result

All passed: [yes or no]. Failures and what was done about them: [fill in]
