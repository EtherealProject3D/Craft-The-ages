# Keeping two computers in sync

**Craft the Ages · Beta 3.1 Build 1.6 · Fabric 26.3**

## First install on the other computer

Already on Build 1.3 or later? Go straight to [Later updates](#later-updates). If the other PC has Build 1.2, close Minecraft there and open the **Fabric 26.3** profile folder in Modrinth. Move its old `craft-the-ages-*.jar` outside `mods` for safekeeping. Put [the Build 1.6 JAR](https://github.com/EtherealProject3D/Craft-The-ages/releases/download/v0.4.0-beta.3.1-build.1.6/craft-the-ages-0.4.0-beta.3.1-build.1.6.jar) in `mods`. Keep one active Craft the Ages JAR and your other mods. If both profiles already have the same optional packs, this is all you need to transfer.

Start the same Fabric profile on both computers. Choose **Craft the Ages** in the upper left of the Minecraft title screen. Compare the installed build numbers before you join. A host on Build 1.3 or later checks the guest's build at login and explains a mismatch. Older hosts lack this check. Existing Build 1.2 towns work without regeneration. Keep backups of important worlds when switching beta versions.

![The Craft the Ages updates and settings menu](preview/b313-updates.png)

## Later updates

1. Return to the title screen and choose **Craft the Ages → Check for updates**. An arrow beside the title-screen button also signals an available update. **What's new** shows the release notes.
2. Choose **Download update** and review the verified files. **Back** cancels before installation.
3. Choose **Install and quit Minecraft**. Give it a few seconds to finish and relaunch that profile in Modrinth. Open **Craft the Ages** again to check the version and result. Repeat on each PC.

The Minecraft menu handles the download and confirmation. A short-lived background task uses Minecraft's own Java runtime after quit so it can replace files that Windows locks while the game is open. There is no extra app to install or keep running.

Automatic checks contact the project's public GitHub release channel once per launch. Turn them off under **Mod settings** to check manually. An offline check can fail without preventing play. The updater checks the file hashes and mod metadata. It can also fetch a required Fabric API update from Fabric's Maven repository. Keep Minecraft 26.3, Java 25, Fabric Loader 0.20.1 or newer and Fabric API installed. Use Modrinth for the loader, Iris and other mods. Dedicated server operators install the matching release JAR on their server before restarting it.

## Optional packs on your home network

Use this on a trusted private network for files you can share between your computers. You can do it before opening a world.

1. On the computer with the packs, open **Craft the Ages → Sync packs over LAN → Share my packs for 10 minutes**. Leave the page open. It displays a local IPv4 address and a one-use pairing code.
2. On the other PC choose **Sync packs over LAN → Receive from the other computer**. Enter the address and code exactly, then **Compare and download**. If the connection fails, check that the computers can reach each other on the same private network. The host uses TCP port 39436. Don't forward it on the router.
3. Install and quit on the receiving PC if any files changed. After relaunch check **Options → Resource Packs** and the Iris shader menu. The transfer preserves your local settings. Enable the packs and shader you want. For music volume use the F7 town slider and Minecraft's jukebox volume.

Only missing or changed files from these locations can transfer. Extra files on the receiver stay put.

| Profile folder | Supported files |
| --- | --- |
| `resourcepacks` | `Faithful 64x - Release 15.zip`, `S03 Prototype` and `Craft the Ages Tavern` |
| `shaderpacks` | `ComplementaryUnbound_r5.10.1.zip` |

The host stops sharing after a completed transfer, when you leave the page, or after ten minutes waiting. Packs and music stay off the public release channel. LAN sharing excludes mods, saves, accounts, controls and configuration.

## Recovering an update

**Restore last update** reverses the most recent in-game installation, including a pack sync. Review it, choose **Install and quit Minecraft**, wait, then relaunch. Restore checks the current files against that update first. It will refuse to overwrite later changes. The button becomes available after the first successful in-game installation. It doesn't manage versions installed manually.

The profile holds snapshots in `Craft the Ages Backups/update-*` and the latest status under `crafttheages-updates/result`. If an install fails, check the most recent `job-*/apply.log` there. If Minecraft can't launch, close it and replace the affected JAR with your saved copy or the previous matching GitHub release. Avoid opening saves with a missing content mod.

## World clock

![Separate day and night sliders and a reset to forty minutes](preview/b313-clock.png)

Open **Craft the Ages → Mod settings**, set daylight and night separately and select **Save clock**. The computer hosting the world controls both lengths. Each slider covers 1–240 real minutes. The default is **20 minutes each**, or 40 minutes per cycle at normal server speed. Sleeping or changing time can still skip part of a cycle.

On first launch, the old unmarked 20 + 10 default becomes 20 + 20. Its original file is saved as `config/crafttheages.properties.before-40-minute-clock`. Other custom lengths are preserved. To keep 20 + 10 deliberately, set that combination again and save it. Dedicated servers use `dayMinutes` and `nightMinutes` in `config/crafttheages.properties`.

## Release checks for maintainers

Choose only the [playtests](town-design.md#automated-routes) affected by the change. Reuse passing results until a specific change calls for a retest. For example, use matching and mismatched clients when changing the login check. Build with `-PtownPreview`, record the tested SHA-256 and push the reviewed commit to main.

Use `tools/Publish-CraftTheAges.ps1 -Version <version> -TestedHash <hash> -Changes "<short notes>"` from a clean checkout. Add `-CheckOnly` for a read-only repository check. The tool uploads the tested JAR and `crafttheages-26.3.properties` to a draft, checks both GitHub asset digests and publishes the tag as the latest build on the project's beta channel. Verify the public downloads against the tested hash. Update the pinned Fabric API version and digest together when changing dependencies.
