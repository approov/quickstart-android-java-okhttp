# Approov Tutorial: Android Java OkHttp

**This tutorial is for Android apps written in Java that use [OkHttp](https://square.github.io/okhttp/) for their API calls.** It adds Approov to a sample app with the [Approov OkHttp package](https://github.com/approov/approov-service-okhttp). Using another language or networking library? See the [other quickstarts](https://approov.io/resource/quickstarts/).

The sample app, Shapes, asks an API for a random shape. Right now, anyone who copies the app's API key gets a shape too. **After this tutorial, only your app does.**

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="readme-images/how-it-works-dark.svg">
  <img alt="Now the Shapes app and anyone with a copied API key both get a shape. After this tutorial the app proves to the Approov cloud that it is genuine, gets a token and sends it with a signed request, so a copied key is rejected." src="readme-images/how-it-works-light.svg">
</picture>

## How the OkHttp package works

You don't rewrite your networking code. `ApproovService.getOkHttpClient()` gives you an `OkHttpClient` with an Approov interceptor added. Send your requests through that client, and the interceptor adds what Approov needs to each one. In this tutorial that is a one-line change, in step 6.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="readme-images/package-dark.svg">
  <img alt="Your code builds requests as before and sends them through the OkHttpClient from ApproovService. That client keeps your own settings and adds an Approov interceptor, which adds the Approov token, fills in secure strings, signs the request if you turn it on, and checks the connection goes to the real API. The interceptor uses the Approov SDK, which talks to the Approov cloud." src="readme-images/package-light.svg">
</picture>

To add Approov to your own app later, follow the [package README](https://github.com/approov/approov-service-okhttp).

## What you will do

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="readme-images/journey-dark.svg">
  <img alt="What the API checks as you go: API key only at step 1, an Approov token from step 7, a signature from step 8, and at step 9 the API key is delivered at runtime as a secure string." src="readme-images/journey-light.svg">
</picture>

Nine steps, about 20 minutes. Each line of code you change is marked with a `STEP` comment and its number.

## Before you start

* An Approov account. Your **config string** is in your onboarding email.
* The [Approov CLI](https://docs.approov.io/getting-started/cli-installation/), signed in. Step 9 needs an admin role.
* [Android Studio](https://developer.android.com/studio) Meerkat 2024.3.1 or later.
* An emulator or phone with Android 6.0 or later.
* This repo:

    ```sh
    git clone https://github.com/approov/quickstart-android-java-okhttp.git
    ```

## Run it

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="readme-images/step-1-dark.svg">
  <img alt="Step 1 of 9, run it. Changes: run the app." src="readme-images/step-1-light.svg">
</picture>

### Run the app

Open the `shapes-app` folder in Android Studio and run the app. Tap **Get shape**.

<img src="readme-images/shapes-good.png" width="240" alt="The Shapes app showing a circle, with only the API key segment of the protection meter filled">

The meter at the top shows what the API checks. Right now it checks only an API key, and the key is inside the app. **Anyone who copies the key gets a shape too.**

<details>
<summary>What else is on the screen</summary>

* **Say hello** checks that the app can reach `https://shapes.approov.io/hello`.
* When a request fails, the card under the shape says why and what to check.
* Each result is also logged under the `Shapes` tag, for example `Shapes GET /v3/shapes 400 token_missing <request ID>`. Include that line if you contact Approov support.
* Each request sends `X-Approov-Quickstart: quickstart-android-java-okhttp`, so the Shapes API can count how many people reach each step.
</details>

## Set up Approov

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="readme-images/part-setup-dark.svg">
  <img alt="You change build.gradle, ShapesApp.java and MainActivity.java, and run approov api -add and approov appsigncert -add in the terminal, so the Approov cloud knows your API and your app." src="readme-images/part-setup-light.svg">
</picture>

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="readme-images/step-2-dark.svg">
  <img alt="Step 2 of 9, set up Approov. Changes: build.gradle." src="readme-images/step-2-light.svg">
</picture>

### Add the package

In `shapes-app/app/build.gradle`, add this line after `implementation libs.okhttp`, then select **Sync Now**:

```groovy
implementation("io.approov:service.okhttp:3.7.2")
```

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="readme-images/step-3-dark.svg">
  <img alt="Step 3 of 9, set up Approov. Changes: terminal." src="readme-images/step-3-light.svg">
</picture>

### Tell Approov about the API

```sh
approov api -add shapes.approov.io
```

<details>
<summary>Why</summary>

The package adds an Approov token only to requests to domains you add here. Approov signs tokens for `shapes.approov.io` with a key the Shapes API knows, so the API can check them.
</details>

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="readme-images/step-4-dark.svg">
  <img alt="Step 4 of 9, set up Approov. Changes: terminal." src="readme-images/step-4-light.svg">
</picture>

### Register your debug certificate

```sh
approov appsigncert -add ~/.android/debug.keystore -storePassword android -autoReg -dev
```

On Windows the keystore is `%USERPROFILE%\.android\debug.keystore`. **The change takes up to 30 seconds to arrive**, so carry on with steps 5 and 6.

<details>
<summary>Why, and what if it fails</summary>

Approov gives a valid token only to an app signed with a certificate you registered. Android Studio signs debug builds with this keystore. `-dev` marks it as a [development certificate](https://docs.approov.io/operations/app-signing-certificates/development-and-testing/), so the app also passes on an emulator and under the debugger. Never use `-dev` for your release certificate.

If this keystore is already registered without `-dev`, the command fails. Find its fingerprint with `approov appsigncert -list`, remove it with `approov appsigncert -remove <fingerprint>`, and add it again.
</details>

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="readme-images/step-5-dark.svg">
  <img alt="Step 5 of 9, set up Approov. Changes: ShapesApp.java." src="readme-images/step-5-light.svg">
</picture>

### Start Approov when the app starts

In `ShapesApp.java`, uncomment the two `STEP 5` lines. Replace `<enter-your-config-string-here>` with your config string:

```java
import io.approov.service.okhttp.ApproovService;
...
        ApproovService.initialize(getApplicationContext(), "<enter-your-config-string-here>");
```

The config string tells the Approov SDK which account your app belongs to, and holds that account's public key. It looks like `#123456#K/XPlLtfcwnWkzv99Wj5VmAxo4CrU267J1KlQyoz8Qo=`. It is not a secret. If you can't find it, run `approov sdk -getConfigString`.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="readme-images/step-6-dark.svg">
  <img alt="Step 6 of 9, set up Approov. Changes: MainActivity.java." src="readme-images/step-6-light.svg">
</picture>

### Send requests through Approov

In `MainActivity.java`, uncomment the `STEP 6` import. Then swap the two `STEP 6` client lines in `getShape()`:

```java
        //OkHttpClient client = new OkHttpClient();
        OkHttpClient client = ApproovService.getOkHttpClient();
```

<details>
<summary>What this client does</summary>

For each request to a domain you added in step 3, it:

* fetches an Approov token and sends it in the `Approov-Token` header
* checks that the connection goes to the real API, using Approov's [Managed Trust Roots](https://docs.approov.io/security-configuration/dynamic-pinning/#managed-trust-roots), so a proxy can't read or change the request

**Say hello** still uses a plain client, because `/hello` is not protected.
</details>

## Prove it's your app

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="readme-images/part-token-dark.svg">
  <img alt="The app proves to the Approov cloud that it is genuine and gets a token. Its request carries the API key, the Approov token and a signature, and the Shapes API checks all three." src="readme-images/part-token-light.svg">
</picture>

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="readme-images/step-7-dark.svg">
  <img alt="Step 7 of 9, prove it's your app. Changes: strings.xml, run the app." src="readme-images/step-7-light.svg">
</picture>

### Check the Approov token

In `strings.xml`, change `v1` to `v3` in `shapes_url`:

```xml
<string name="shapes_url">https://shapes.approov.io/v3/shapes/</string>
```

Run the app and tap **Get shape**. You should see:

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="readme-images/meter-v3-dark.svg">
  <img alt="Protection meter with API key and Approov on, Signature off" src="readme-images/meter-v3-light.svg">
</picture>

**A copied key is no longer enough.** The v3 endpoint also needs a valid Approov token, and only your app, on a device that passed Approov's checks, gets one. No shape? See [If you don't get a shape](#if-you-dont-get-a-shape).

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="readme-images/step-8-dark.svg">
  <img alt="Step 8 of 9, prove it's your app. Changes: ShapesApp.java, terminal, strings.xml, run the app." src="readme-images/step-8-light.svg">
</picture>

### Sign each request

1. In `ShapesApp.java`, uncomment the `STEP 8` import and the `STEP 8` lines.
2. Put each app install's public key in its token, so the API can check signatures:

    ```sh
    approov policy -setInstallPubKey on
    ```

3. In `strings.xml`, change `v3` to `v5` in `shapes_url`.

Run the app and tap **Get shape**. You should see:

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="readme-images/meter-v5-dark.svg">
  <img alt="Protection meter with API key, Approov and Signature all on" src="readme-images/meter-v5-light.svg">
</picture>

<details>
<summary>Why sign requests</summary>

A token proves the app is genuine, but someone who captures a token could attach it to a different request until it expires. A signature covers the request itself, and is made with a key that never leaves this app install: it is held in the Android Keystore. The package adds `Signature` and `Signature-Input` headers to each request that carries a token.

The `STEP 8` lines must come after `initialize`, because `initialize` resets the configuration. If message signing is off for your account, you still get a shape, and the meter says the requests are not signed. More in [message signing](https://github.com/approov/approov-service-okhttp/blob/main/ADVANCED.md#message-signing).
</details>

## Runtime Secrets

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="readme-images/part-secret-dark.svg">
  <img alt="Your code sends a placeholder. The Approov package swaps in the real key, which the Approov cloud delivers at runtime as a secure string only to a genuine app, and the Shapes API gets the real key." src="readme-images/part-secret-light.svg">
</picture>

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="readme-images/step-9-dark.svg">
  <img alt="Step 9 of 9, Runtime Secrets. Changes: strings.xml, terminal, ShapesApp.java, run the app." src="readme-images/step-9-light.svg">
</picture>

### Deliver the API key at runtime

Use this when you can't change the API, for example when a third party runs it. With Approov Runtime Secrets, the key no longer ships in your app. Approov stores it as a **secure string** and delivers it at runtime, only to your genuine app.

1. In `strings.xml`, change `v5` back to `v1` in `shapes_url`, and replace the API key with a placeholder:

    ```xml
    <string name="shapes_api_key">shapes_api_key_placeholder</string>
    ```

2. Store the real key in Approov as a secure string:

    ```sh
    approov secstrings -addKey shapes_api_key_placeholder -predefinedValue yXClypapWNHIifHUWmBIyPFAm
    ```

3. In `ShapesApp.java`, uncomment the `STEP 9` line.

Run the app and tap **Get shape**. You get a shape, **but the key is no longer in the app.** The app sends the placeholder, and the package swaps in the secure string just before the request leaves, only on a device that passed Approov's checks.

<details>
<summary>More about secure strings</summary>

The `STEP 9` line tells the package that the `Api-Key` header holds the name of a [secure string](https://docs.approov.io/backend-integration/secure-strings/). You can use both approaches in one app: tokens for the APIs you run, secure strings for the ones you don't.
</details>

## If you don't get a shape

The card under the shape says what went wrong. Tap the copy button to copy the request ID for support.

<img src="readme-images/shapes-token-missing.png" width="240" alt="The Shapes app showing a token_missing rejection with a hint">

| The card shows | Check |
|---|---|
| `token_missing` | Step 6 is done, and `approov api -list` shows `shapes.approov.io` (step 3). |
| `token_signature_invalid` | The device failed Approov's checks. Check step 4, and wait 30 seconds after it. |
| `api_key_invalid` | In step 9, check the `secstrings` command and the `STEP 9` line. |
| Not sent, with an ARC | Approov stopped the request. Send the ARC to support, or [decode it](https://docs.approov.io/app-integration/frontend/attestation/#decoding-an-attestation-response-code). |
| Not sent, pinning check | A proxy such as Charles or mitmproxy is intercepting traffic. Turn it off. |

<details>
<summary>Still stuck</summary>

* See why a device failed: turn on the package's debug log, then look in logcat for the token line and its `arc` value. More in [diagnostics](https://github.com/approov/approov-service-okhttp/blob/main/ADVANCED.md#diagnostics).

    ```sh
    adb shell setprop log.tag.ApproovService DEBUG
    ```

* See your account's results with `approov metrics`. They show up within a minute.
* If your device fails your security policy, for example because it is rooted, force the device that fetched a token most recently to pass:

    ```sh
    approov forcepass -addDevice latest
    ```
</details>

## Next: your own app

The Shapes API did the server side for you. For your own app:

1. Add Approov with the [package README](https://github.com/approov/approov-service-okhttp).
2. [Check Approov tokens on your backend](https://docs.approov.io/getting-started/integrate-backend/). Until your backend checks them, your API is not protected.
3. [Register your release signing certificate](https://docs.approov.io/getting-started/add-app-signing-certificates/).
4. [Go live](https://docs.approov.io/getting-started/go-live/): monitor first, then reject requests without a valid token.
