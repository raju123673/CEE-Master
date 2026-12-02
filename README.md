# CEE Master — Medical CEE Android app

This is a native Android starter app for Nepal Medical CEE preparation.

## No Android Studio needed: build the APK with GitHub

1. Sign in to GitHub and create a **new repository** named `CEE-Master` (a public or private repository is fine).
2. On the new repository page, choose **Add file → Upload files**.
3. Extract this ZIP on your computer, open the extracted `CEEMasterAndroid` folder, and upload **all its contents**, including the hidden `.github` folder. The `.github/workflows/build-apk.yml` file is what automatically builds the APK.
   - If your file picker hides `.github`, enable viewing hidden files, or create `.github/workflows` in the GitHub website and add `build-apk.yml` with the workflow content from this project.
4. Commit the files to the `main` branch.
5. Open the repository's **Actions** tab. Select **Build CEE Master APK**, then choose **Run workflow** if it has not started automatically.
6. Wait for the workflow to finish with a green check mark.
7. Open the completed workflow run. Under **Artifacts**, download `CEE-Master-debug-APK`.
8. Extract the downloaded artifact ZIP. It contains `app-debug.apk`. Transfer that APK to your Android phone and install it. Android may ask you to allow installation from the file manager.

GitHub Actions builds the APK in the cloud; Android Studio is not required on your computer.

## App features in this starter
- Offline local question storage
- Bulk paste importer
- Add, edit and delete MCQs
- Subject tagging and subject-filtered tests
- Timed mock tests (default 180 minutes)
- Answer selection and previous/next navigation
- Submit, score summary and answer review
- Default scoring: +1 correct, −0.25 incorrect, 0 unanswered

## Import format

Paste multiple MCQs in this format, with a blank line between questions:

Q1. Which organelle produces most cellular ATP?
A. Nucleus
B. Mitochondria
C. Ribosome
D. Golgi body
Answer: B
Subject: Biology
Explanation: Mitochondria are the main site of aerobic ATP production.

Each imported question needs four options and an A–D answer. Subject and explanation are optional. Questions that do not meet the required format are skipped.

## Important
- This starter does not contain a preloaded 1,000-question database; import your own questions. Only copy/reuse question material you have permission to use.
- The GitHub workflow creates a **debug APK** suitable for installing and testing. It is not a Play Store release build.
- The app is a starter version and should be tested before relying on it for exam preparation.
