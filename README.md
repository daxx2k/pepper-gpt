# PepperGPT

[![Buy me a coffee](https://img.shields.io/badge/Buy_me_a_coffee-Support_my_projects-FFDD00?logo=buymeacoffee&logoColor=000000)](https://buymeacoffee.com/daxx2k)

<img src="Icon/ic_launcher.png" alt="PepperGPT icon" width="140" />

**Talk to a robot, ask questions, share stories and explore ideas together.**

Pepper is a human-shaped robot made by SoftBank Robotics. She has a face, moving arms and a tablet on her chest, and is designed to interact with people.

PepperGPT is an app for **Pepper 2.9 Android**. It brings conversational AI, like ChatGPT, to the robot and provides an **English/Italian conversation switch**. Instead of typing into a chat window, you speak to her. She answers aloud, moves her arms as she speaks, and uses her tablet to show messages and pictures.

You can have a conversation in English or Italian, ask her to tell an illustrated story, find a recipe, create a picture, check the weather or play internet radio. You can also choose her voice and personality, and interrupt her speech by touching her head or hand.

PepperGPT uses OpenAI's AI models and adds robot interaction and these activities around the conversation. It is a community project, rather than an official ChatGPT application.

The app runs on Pepper without a companion PC. AI conversation, OpenAI voices and image generation need an Internet connection and your own OpenAI API key.

## What PepperGPT does

- **Voice conversation:** talk with Pepper in English or Italian, with conversation history shown on her tablet.
- **Voice and personality choices:** use Pepper's native voice or the current integration's OpenAI Coral/Marin voices; choose a personality preset or write your own prompt.
- **Illustrated storytelling:** Pepper narrates a story while generated illustrations appear on the tablet.
- **Recipes:** request cooking ideas with written instructions and an accompanying picture.
- **Creative images and photos:** generate illustrations or use Pepper's camera for imaginative photo transformations.
- **Weather and time:** ask about conditions or the time in a city, with a configurable default city.
- **Internet radio:** open a dedicated player with station buttons, volume controls and optional dance animations. Flexible listening requests can be interpreted through the configured chat model.
- **Embodied interaction:** contextual speaking gestures, head/hand touch to interrupt speech, and face following through Pepper's native awareness.

The current robot integration also provides an ENG/ITA conversation switch, voice-volume controls, themes and full-image viewing. Menus remain in English when Italian conversation is selected.

For example, you can say:

- “Tell me a story about a robot exploring the moon.”
- “Dammi una ricetta per la pasta.”
- “What's the weather today?”
- “Pepper, metti della musica di sottofondo.”

These capabilities describe the restored robot integration. The source release contains separate development and integration baselines, explained below.

## Download PepperGPT 2.9.0

[Download the signed APK](https://github.com/daxx2k/pepper-gpt/releases/download/v2.9.0/PepperGPT-2.9.0-armv7.apk) for **Pepper 2.9 Android** (Android 6.0 / API 23, ARMv7). The [release page](https://github.com/daxx2k/pepper-gpt/releases/tag/v2.9.0) includes the SHA-256 checksum.

Tap **Start Listening** for hands-free GPT-Live conversation in English or Italian, using Marin by default. Pepper detects when you finish speaking and shows when she is listening, thinking and replying. The audio queue handles bursts of audio fragments during longer replies. The interface folds into a status icon after ten seconds without touch, and a tap brings the controls back.

In **Settings > Conversation standby**, choose how many minutes without detected user input should stop listening: the default is **5 minutes**, values from 1 to 120 are supported, and **0 disables the timer**. This closes only the microphone and voice session; Pepper stays on and the app stays open. Press Listen to resume.

Stories, recipes, radio and other full-screen modules **close the Live session**. Interrupt narration by touching Pepper's head/hand or using the tablet controls. Spoken stop commands inside those modules are not supported in this stable version. The unverified software echo-cancellation experiment is excluded.

Ask for current news or recent public information and Pepper can search the web, summarise the result in the selected language and answer directly without displaying a source list. **Settings > Web search** lets you disable these lookups. Ordinary knowledge questions do not automatically search; camera scenes and private memories stay on their existing routes. Longer searches use brief, varied Marin waiting cues that stop when the result is ready. Source lists are hidden by design.

GPT-Live has duration-based API charges. As of 4 December 2026, the active voice rate is **USD 0.05/minute**. Web search is **USD 10 per 1,000 search calls**, plus model tokens; delegated text, images and other service usage are separate. This app closes its voice session on standby rather than keeping a discounted server standby open. Check [OpenAI pricing](https://developers.openai.com/api/docs/pricing) for current rates.

Choose **Interview Mode** in the personality picker for an unscripted conversation with Pepper in English or Italian. If the OpenAI API reports depleted credits, Pepper explains how to continue using her native voice.

Pepper rotates gestures within nine conversational families. She waves when greeted and varies gestures for lists, showing the tablet or a hand, congratulations, empathy, jokes and listening acknowledgments.

The radio visualizer has 12 frequency bands driven by the station audio. It fills the screen after ten seconds of playback without touch. Tap the screen to bring back stations and volume while playback continues.

The APK includes illustrated stories, recipes, weather, radio, on-demand vision and local memory. In Settings, enter your own API keys. Optional SSH helpers require your own robot settings and a verified host key. The download contains no embedded credentials, private settings or chat history.

The downloadable APK uses the restored integration. The Gradle project in `Android/PepperGPT` is a separate development baseline. The integration helpers are in `tools/stable-voice` and `tools/patch-*.py`. See the [packaging notes](tools/release/README.md) for details and the limits of source-only reproduction.

## Requirements and configuration

This project targets **Pepper 2.9 with the Android tablet**, running **Android 6.0 / API 23 on 32-bit ARMv7**. The app uses Pepper's QiSDK robot connection for robot interaction.

In Settings, provide:

- Your OpenAI API key for AI conversation and creative features.
- Your OpenWeather API key for weather.
- A default city and your preferred personality.
- Optional robot SSH settings with a verified SSH host key, where required by the existing robot helpers.

In **Settings > AI models**, you can specify separate model IDs for the text conversation path, stories/recipes and image analysis. The three text/vision defaults are `gpt-5.6-luna`. The independent Live voice model defaults to `gpt-live-1.1`. Blank fields use those defaults; Restore defaults fills them for review before Save. Speech and generated-image models are separate.

Custom models must support the API features used by their module, including Chat Completions, image input for vision and function calling. The optional web lookup additionally requires Responses API `web_search` support from the selected chat model. Account access, usage costs and future API compatibility depend on the selected models. A new API contract may require a code update.

Unambiguous short radio commands are handled locally. More flexible audio-related wording uses an isolated intent request to the configured chat model; it can add several seconds. Ordinary conversations and the other feature APIs keep their existing request/response format.

## Build the development app

Use Java 11, Gradle 7.2, Android Gradle Plugin 7.1.3, Kotlin 1.4.0, Android SDK 28 and Build Tools 30.0.3.

Open `Android/PepperGPT` in Android Studio, or copy its `local.properties.example` to `local.properties` and set your own SDK path. From that directory, run:

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
```

Use the ARMv7 APK for Pepper; x86 is not the tablet ABI. Build outside a synchronized directory if generated files are locked. See the baseline distinction above before deploying a development build over an existing installation.

## Validation and privacy

The development build and fourteen unit tests passed. Separate checks cover Italian feature routing and semantic radio intent; a user confirmed that an indirect Italian request opened the player and produced audible music on Pepper. This is not a full physical regression of every module. See `CODE_REVIEW.md` for scope and remaining limitations.

Personal configuration, conversation history, logs, recovery files, credentials, signing keys and private APKs are excluded from this repository and downloadable APK. Use your own credentials and keep them out of Git. See `SECURITY.md` and `THIRD_PARTY.md` for security notes and component attribution. Existing asset and dependency rights are not reassigned.
