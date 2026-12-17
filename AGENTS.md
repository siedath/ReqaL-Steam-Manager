# ReqaL Steam Manager

- Work from the current main branch of siedath/ReqaL-Steam-Manager. Use English for public documentation and Turkish for the app.
- Keep the version name and code in AndroidManifest.xml current. Update both guides and CHANGELOG.md for a release.
- Run bash verify.sh with the local signing directory and check the APK signer before distributing an update. Use synthetic data for tests.
- For updates requested for publication, publish the verified source to main as a fast-forward against the inspected parent. Check the remote head and tree. Preserve changes made by other contributors.
- Keep signing keys, local paths, logs, passwords, tokens, real account data and device screenshots out of the repository. Do not publish build directories or CI test APKs.
