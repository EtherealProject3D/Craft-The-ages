# Keeping two computers in sync

**Craft the Ages · Beta 3.1 Build 1.20 · Fabric 26.3**

## Open the settings

Since Build 1.9 the settings are in the mod list. With Mod Menu 21.0.3, choose **Mods → Craft the Ages → Configure**. Without Mod Menu, choose **Options → Craft the Ages**. The home page has both tavern volume sliders, **Clock & settings**, **Updates** and **Sync packs over LAN**. Leave your world before previewing audio, installing or restoring an update, or changing LAN preferences.

If the other computer still has Build 1.3–1.8, [update it using the old title-screen button](#later-updates) first.

## First install on the other computer

Already on Build 1.3 or later? Go straight to [Later updates](#later-updates). If the other PC has Build 1.2, close Minecraft there and open the **Fabric 26.3** profile folder in Modrinth. Move its old `craft-the-ages-*.jar` outside `mods` for safekeeping. Put [the Build 1.20 JAR](https://github.com/EtherealProject3D/Craft-The-ages/releases/download/v0.4.0-beta.3.1-build.1.20/craft-the-ages-0.4.0-beta.3.1-build.1.20.jar) in `mods`. Keep one active Craft the Ages JAR and your other mods. [Join a sharing LAN host](#optional-packs-on-your-home-network) to download the supported packs.

Start the same Fabric profile on both computers. Compare the installed build numbers before you join. A host on Build 1.3 or later checks the guest's build at login and explains a mismatch. Existing Build 1.2 towns work without regeneration. Keep backups of important worlds when switching beta versions.

## Later updates

1. Return to the title screen. On Builds 1.3–1.8 choose **Craft the Ages → Check for updates**. On Build 1.9 or later [open the settings](#open-the-settings) and choose **Updates → Check for updates**.
2. Choose **What's new** for release notes, then **Download update** to review the verified files. You can cancel before installation.
3. Choose **Install and quit Minecraft**. Wait a few seconds, then relaunch that profile in Modrinth. Open **Updates** in the new settings to check the version and result. Repeat on each PC.

The Minecraft menu handles the download and confirmation. A short-lived background task uses Minecraft's own Java runtime after quit so it can replace files that Windows locks while the game is open. There is no extra app to install or keep running.

Automatic checks contact the project's public GitHub release channel once per launch. Turn them off under **Clock & settings** to check manually. An offline check can fail without preventing play. The updater checks the file hashes and mod metadata. It can also fetch a required Fabric API update from Fabric's Maven repository. Keep Minecraft 26.3, Java 25, Fabric Loader 0.20.1 or newer and Fabric API installed. Use Modrinth for the loader, Iris and other mods. Dedicated server operators install the matching release JAR on their server before restarting it.

## Optional packs on your home network

[Update both computers](#later-updates) to Build 1.20. Use a trusted private network and files you have permission to share. Existing worlds work.

Both computers need Build 1.20 for NPC table service, the polishing animation and food pickup. In a tavern workshop, hold **V** to confirm the plot and the block under the crosshair. Each player can also hold **V** to click a [Creative hotbar slot](working-taverns.md#creative-hotbar). The host detects moved tavern boards and dining chairs. The update includes the [five tavern banners](working-taverns.md#identify-a-tavern), casks, dispensers, counters, glassware and plated meals in the JAR. Keep the complete Build 1.13 sound pack if both PCs already have it. The music discs use the same private recordings as the taverns. Only the host needs the [Working Taverns](working-taverns.md) save. Open it first, then open to LAN. Existing bars keep their equipment. You can [refit them in Creative](working-taverns.md#refit-a-bar-in-creative) without replacing the save.

Build 1.13 and later recognize the [normalized tavern recordings](town-design.md#prepare-a-private-sound-pack). The host needs the updated private sound pack as well as the mod. Guests with the complete Build 1.12 pack receive 66 changed files (about 370 MB). Both players keep their volume settings.

1. **Host with the packs** — [open settings](#open-the-settings) and choose **Sync packs over LAN → Share with guests in my LAN worlds**. Turn it on once. This preference starts off. While enabled, any player who joins a world you open to LAN from your private network can receive the listed packs.
2. **Second computer** — restart with the updated JAR and join that world. **Download when joining LAN** starts on. Leave it on for automatic updates. The transfer runs over the game connection and needs no pairing code or extra port. Dedicated servers do not offer this transfer.
3. Watch for the download message, then the verified file count. You can play while the files transfer. A first download of all 80 files is about 393 MB. The guest enables **Craft The Ages** and reloads resources in the same session. It keeps existing graphics preferences. Choose **Faithful** or **S03 Prototype** in **Options → Resource Packs** and **Complementary Unbound** in Iris if desired.

Both computers check the list, sizes and SHA-256 hashes bundled with the JAR. Only missing or changed files transfer. Each folder pack must be complete on the host. The guest stages the files before installing them and backs up any files it replaces. Extra files stay put. If the connection drops during download, rejoin to retry. To restore earlier files, switch off automatic downloads first, then [restore the last update](#recovering-an-update).

### Manual transfer for custom packs

Use pairing if the host has a custom recording or a pack revision outside the release list. The manual transfer accepts supported files from the paired host. Turn off **Download when joining LAN** if you want to keep a custom version of a listed file.

Since Build 1.8, the mod renames `resourcepacks/Craft the Ages Tavern` to `resourcepacks/Craft The Ages` on launch and keeps an enabled pack selected. If both folders exist, the rename leaves both intact and LAN sync prefers the new folder.

1. On the computer with the packs, choose **Sync packs over LAN → Share my packs for 10 minutes**. Leave the page open. It displays a local IPv4 address and a one-use pairing code.
2. On the other PC choose **Sync packs over LAN → Receive from the other computer**. Enter the address and code exactly, then **Compare and download**. If the connection fails, check that the computers can reach each other on the same private network. The host uses TCP port 39436. Don't forward it on the router.
3. If files changed, choose **Install and quit Minecraft** on the receiving PC. Wait a few seconds, then relaunch the profile in Modrinth. Minecraft enables **Craft The Ages** automatically. If all files already match, the receiving game enables the pack immediately, even if it was switched off.

Only **Craft The Ages** is selected automatically. Choose other packs and shaders yourself under **Options → Resource Packs** and in Iris. Only missing or changed files from these locations transfer. Extra files on the receiver stay put.

| Profile folder | Supported files |
| --- | --- |
| `resourcepacks` | `Faithful 64x - Release 15.zip`, `S03 Prototype` and `Craft The Ages` |
| `shaderpacks` | `ComplementaryUnbound_r5.10.1.zip` |

Manual sharing stops after a completed transfer, when you leave the page, or after ten minutes waiting. Packs and music stay off the public release channel. Both methods exclude mods, saves, accounts, controls and configuration.

### Two-player tavern music check

1. Join the host from a test profile with the matching JAR and no packs. Wait for the download and reload. Check that **Craft The Ages** is selected and the other packs remain optional.
2. Without restarting, stand together in an Alehouse or Games Hall at 19:00. Music plays between **16:00 and 02:00**. Each computer plays its own copy, so you may hear different parts of the playlist.
3. Under **F7 → Town design**, mute **Tavern music** on one PC and **Tavern ambience** on the other. The first player should hear only the tavern crowd and room effects, the second only music. Restore both sliders.
4. Compare a Merchant's House, Stone Taproom or Garden Tavern. The original recording contains its own ambience and plays without the extra crowd track.
5. Take a jukebox outside the tavern. Try **Alehouse Music Disc**, **Games Hall Music Disc** and **Tavern Music Disc**. Compare what each player hears near the jukebox, then walk away or eject the disc. Jukebox playback uses **Jukebox/Note Blocks** independently of the two tavern sliders.

If one PC is quiet, confirm **Craft The Ages** is under **Selected** in **Options → Resource Packs**. Raise both tavern sliders and Minecraft's **Master Volume**, **Jukebox/Note Blocks** and **Ambient/Environment** above zero. Minecraft's **Music** slider can stay off. If the crowd track or style music is missing, check the host's pack and sync again.

## Recovering an update

**Updates → Restore last update** reverses the most recent in-game installation, including a pack sync. Review it, choose **Install and quit Minecraft**, wait, then relaunch. Restore checks the current files against that update first. It will refuse to overwrite later changes. The button becomes available after the first successful in-game installation. It doesn't manage versions installed manually.

The profile holds snapshots in `Craft the Ages Backups/update-*` and the latest status under `crafttheages-updates/result`. If an install fails, check the most recent `job-*/apply.log` there. If Minecraft can't launch, close it and replace the affected JAR with your saved copy or the previous matching GitHub release. Avoid opening saves with a missing content mod.

## World clock

[Open the settings](#open-the-settings) and choose **Clock & settings**. Set daylight and night separately and select **Save clock**. The computer hosting the world controls both lengths. Each slider covers 1–240 real minutes. The default is **20 minutes each**, or 40 minutes per cycle at normal server speed. Sleeping or changing time can still skip part of a cycle.

If everyone online is playing a [tavern game](town-design.md#tavern-games), time of day pauses automatically. Opponents can be human or computer-controlled. An idle player anywhere on the server keeps time moving. The pause leaves the host's clock settings and the turn timers alone. To check autosaving, play checkers while the clock is paused, let the host save, then make another legal move. After resigning, check that time advances again unless another pause is active.

On first launch, the old unmarked 20 + 10 default becomes 20 + 20. Its original file is saved as `config/crafttheages.properties.before-40-minute-clock`. Other custom lengths are preserved. To keep 20 + 10 deliberately, set that combination again and save it. Dedicated servers use `dayMinutes` and `nightMinutes` in `config/crafttheages.properties`.

## Release checks for maintainers

The automatic transfer catalog is `src/preview/resources/ages/lan-assets.tsv`. When a pack changes, update its approved relative paths, sizes and SHA-256 values before building. Keep all actual packs and recordings private. To check incremental downloads, compile `src/previewTest/java/ages/update/LanAssetCheck.java` against the release JAR and run `ages.update.LanAssetCheck` with the current and previous pack fixture roots as its two arguments. The check uses a temporary guest profile and covers invalid offers, interruption, restore and matching files.

Choose only the [playtests](town-design.md#automated-routes) affected by the change. Reuse passing results until a specific change calls for a retest. For example, use matching and mismatched clients when changing the login check. Build with `-PtownPreview`, record the tested SHA-256 and push the reviewed commit to main.

Use `tools/Publish-CraftTheAges.ps1 -Version <version> -TestedHash <hash> -Changes "<short notes>"` from a clean checkout. Add `-CheckOnly` for a read-only repository check. The tool uploads the tested JAR and `crafttheages-26.3.properties` to a draft, checks both GitHub asset digests and publishes the tag as the latest build on the project's beta channel. Verify the public downloads against the tested hash. Update the pinned Fabric API version and digest together when changing dependencies.
