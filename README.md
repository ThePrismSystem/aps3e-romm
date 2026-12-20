# This fork: aPS3e RomM

aPS3e RomM adds [RomM](https://github.com/rommapp/romm) to aPS3e. Sign in to your RomM server with "RomM" in the menu, and the PS3 games in your RomM library show up beside the ones in your ISO folder. A game streams through [RomM-On-Demand](https://github.com/ThePrismSystem/RomM-On-Demand) while you play, so it starts before all of it has arrived.

- It plays decrypted `.iso` images. Zipped games, packages and encrypted images with a separate key don't work from RomM.
- What was downloaded stays in a cache, and the next start uses that.
- A game that is both on the device and in RomM shows once, as the local copy.
- aPS3e reads a game's serial and icon from the disc. For a game in RomM it does that when you first start it. Until then you see RomM's cover, and the game has no options.
- Saves sync with RomM, for games on the device too. RomM's save comes down before the game starts and the device's save goes up when you quit. When RomM has a save this device hasn't seen, you pick which one to play with; "RomM saves" in a game's menu opens the same choice at any time.
- Savestates, trophies and installed game data stay on the device.
- "Show RomM Streaming Stats" in the RomM settings shows the download speed and how much of the game is cached.

It installs beside aPS3e as its own app (`io.github.theprismsystem.aps3eromm`) and needs the PS3 firmware installed again. Release tags name the aPS3e version they are based on, such as `2.44-romm.1`. Please don't report problems with this fork to aPS3e.

Other apps start a game with the activity `aenu.aps3e.RomMStartActivity`. It takes the same extras as aPS3e's `EmulatorActivity`, or a game in RomM as the intent's address: `romm://<file ID>/<name>`.

To build it on Linux, install NDK 27.0.12077973, CMake 3.31.6 and Ninja, then:

```sh
git submodule update --init external/RomM-On-Demand
external/RomM-On-Demand/android/build-libromm.sh arm64-v8a romm/sdk
sh ./gradlew :app:assembleRelease
```

`app/build.gradle.bak` is used as it is; it doesn't need to be renamed.

# aPS3e

Free Version
<a href="https://play.google.com/store/apps/details?id=aenu.aps3e&pcampaignid=web_share">
<img src="https://play.google.com/intl/en_us/badges/static/images/badges/en_badge_web_generic.png" alt="Get it on Google Play" height="80"/>
</a>

Donation Version
<a href="https://play.google.com/store/apps/details?id=aenu.aps3e.premium&pcampaignid=web_share">
<img src="https://play.google.com/intl/en_us/badges/static/images/badges/en_badge_web_generic.png" alt="Get it on Google Play" height="80"/>
</a>

FAQ:
[Here](https://github.com/aenu1/aps3e/wiki/FAQ-for-aPS3e_EN)

Compilation Steps (Windows using Android Studio):

Rename app/build.gradle.bak to app/build.gradle  and complete the signing information.

LICENSE:

Please check the LICENSE file under the appropriate file header and directory for detailed information.


--------

常见问题解答:
[这里](https://github.com/aenu1/aps3e/wiki/FAQ-for-aPS3e_EN)

编译步骤(Windows下，使用Android Studio)

1:
重命名 app/build.gradle.bak为app/build.gradle，并补全签名信息

协议:
请检查相应文件头和目录下的许可证文件以获取详细信息。
