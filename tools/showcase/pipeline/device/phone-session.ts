/**
 * The phone's part of a scene group: a freshly wiped emulator set up for the scenes (or, for --reuse-emulator, the one
 * a run kept), the scenes run on it as instrumentation, and what they leave pulled into the run's folder.
 *
 * Setup installs the apps, restores the seed backup (seed/generate.ts) into the benchmark build at the showcase moment
 * and, for the translation scenes, readies on-page translation, and for the enhancement scenes, upscaling. Those two run
 * at the real time, because the text recognition and upscaling models download over HTTPS. Then the scenes run at the
 * showcase moment.
 */
import { mkdtempSync, rmSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { setTimeout as sleep } from "node:timers/promises";
import { CONTENT_SERVER_PORT } from "../../content/content-server.ts";
import { profiles } from "../../seed/library-plan.ts";
import { MIHON_BACKUP_NAME } from "../../seed/mihon-backup.ts";
import { LIBRARY_UPDATED_AT, SHOWCASE_NOW, YEAR_RECAP_EDITION } from "../../seed/showcase-clock.ts";
import { SYNC_SERVER_PORT } from "../sync/sync-server.ts";
import { timed } from "../timed.ts";
import { encodeForWeb } from "../web-clip.ts";
import { attachedSerials, Device } from "./adb.ts";
import { editDatabase } from "./app-database.ts";
import { COMPARE_PICTURE_NAME, writeComparePicture } from "./compare-picture.ts";
import { atRealTime, pinShowcaseClock, useRealClock } from "./device-clock.ts";
import { awaitIdle } from "./device-idle.ts";
import { bootShowcaseEmulator, SHOWCASE_SERIAL, shutDown } from "./emulator.ts";
import { writeExtensionStore } from "./extension-store.ts";
import { CAPTURE_DIRECTORY, FAILURE_DIRECTORY, READY_SIGNAL, runInstrumentation } from "./instrumentation.ts";
import { installMpvAddon } from "./mpv-addon.ts";
import { installOfflineTranslator, startOfflineTranslator } from "./offline-translator.ts";
import { writePreferences } from "./shared-preferences.ts";
import { checkStatusBar, freezeStatusBar, restoreStatusBar } from "./status-bar.ts";

const APP_ID = "app.katari.benchmark";
const APP_PREFERENCES = `${APP_ID}_preferences.xml`;
const APP_DATABASE = "tachiyomi.db";
const LIBRARY_UPDATE_DURATION_MS = 40_000;
const RECAP_SHARE_IMAGE = `/data/data/${APP_ID}/cache/shared_image/statistics_recap.png`;
const SEED_NAME = "showcase.tachibk";
// App state is kept per profile; the restore creates the seed's profiles with ids from 1 in plan order.
const PERSONAL_PROFILE_ID = profiles.findIndex((profile) => profile.name === "Personal") + 1;
/** What the sync shots and the docs call the phone; the app names the device after the system's device name. */
const DEVICE_NAME = "Phone";
const READY_POLL_MS = 500;

export interface PhoneOptions {
  appApk: string;
  extensionApk: string;
  captureApk: string;
  seed: string;
  /** The Mihon backup the bring-over scenes open (seed/mihon-backup.ts). */
  mihonBackup: string;
  /** The content server's folder (content/fetch.ts). */
  served: string;
  /** The keystore the app is signed with, which signs the mpv add-on for it. */
  debugKeystore: string;
  /** Where the scenes' stills and clips go. */
  out: string;
  /** Uses the emulator a run with keep left, already set up, rather than a fresh one. */
  reuse: boolean;
  /** Leaves the emulator running when the session closes. */
  keep: boolean;
}

export interface PhoneScenes {
  /** Whether a scene translates with Offline Translator, which setup then installs and readies on-page translation for. */
  translates: boolean;
  /**
   * Whether a scene upscales, which setup then installs the mpv add-on for, puts the picture to compare among the
   * device's pictures, and downloads the upscaling models for.
   */
  enhances: boolean;
  /** The phone scenes that find the Personal profile's year recap opened; see scenes.ts. */
  yearRecapOpened: string[];
  /** The scene that records the recap clip and leaves the image the recap shares. */
  recap: string;
}

export class PhoneSession {
  private readonly device: Device;
  private readonly options: PhoneOptions;
  private readonly scenes: PhoneScenes;
  private readonly ran: string[] = [];
  /** When, in real time, the running scene set the clock to the showcase moment. */
  private clockPinnedAt = 0;
  /** Where the scenes open the Mihon backup, as a content uri; every scene gets it as its `mihonBackup` argument. */
  private mihonBackupUri = "";

  private constructor(device: Device, options: PhoneOptions, scenes: PhoneScenes) {
    this.device = device;
    this.options = options;
    this.scenes = scenes;
  }

  /** Boots and sets up the emulator, or takes the one a run kept. On failure, saves why and shuts it down. */
  static async open(options: PhoneOptions, scenes: PhoneScenes): Promise<PhoneSession> {
    const device = options.reuse ? reusedEmulator() : await timed("booting the emulator", bootShowcaseEmulator);
    const session = new PhoneSession(device, options, scenes);
    try {
      // The apps reach the content and sync servers on the emulator's loopback, as the desktop app reaches them on the
      // host's.
      device.reversePort(CONTENT_SERVER_PORT);
      device.reversePort(SYNC_SERVER_PORT);
      if (!options.reuse) await session.prepare();
      session.mihonBackupUri = await session.pushShared(options.mihonBackup, MIHON_BACKUP_NAME);
      device.shell(`rm -rf ${CAPTURE_DIRECTORY} ${FAILURE_DIRECTORY}`);
      await timed("waiting for the device to settle", () => awaitIdle(device));
    } catch (error) {
      session.saveDiagnostics();
      await session.close();
      throw error;
    }
    return session;
  }

  async run(scene: string, args: Record<string, string> = {}): Promise<void> {
    // Times shown relative to now, such as "opened 27 minutes ago", would otherwise depend on how long the scenes
    // before took, and cross a minute in some runs but not in others.
    pinShowcaseClock(this.device);
    this.clockPinnedAt = Date.now();
    // Every scene starts the app afresh, so it reads this, whatever the scenes before it opened.
    const yearRecapOpened = this.scenes.yearRecapOpened.includes(scene);
    editDatabase(this.device, APP_ID, APP_DATABASE, (database) => {
      database.prepare("DELETE FROM year_recaps_opened WHERE profile_id = :profileId").run({
        profileId: PERSONAL_PROFILE_ID,
      });
      if (!yearRecapOpened) return;
      database
        .prepare("INSERT INTO year_recaps_opened(profile_id, edition) VALUES (:profileId, :edition)")
        .run({ profileId: PERSONAL_PROFILE_ID, edition: YEAR_RECAP_EDITION });
    });
    await restoreStatusBar(this.device, `before ${scene}`);
    await runInstrumentation(this.device, APP_ID, scene, { mihonBackup: this.mihonBackupUri, ...args });
    checkStatusBar(this.device, `after ${scene}, so its stills show it`);
    this.ran.push(scene);
  }

  /**
   * Runs [scene], and [alongside] beside it once the scene signals that it is ready for it, handing it the scene's end,
   * then waits for both. A scene that ends without signalling fails, having never had what it waited for.
   */
  async runAlongside(
    scene: string,
    args: Record<string, string>,
    alongside: (ended: Promise<void>) => Promise<void>,
  ): Promise<void> {
    this.device.shell(`rm -f ${READY_SIGNAL}`);
    let ended = false;
    const running = this.run(scene, args).finally(() => {
      ended = true;
    });
    while (!ended && !this.device.shell(`ls ${READY_SIGNAL} 2>/dev/null || true`).includes(READY_SIGNAL)) {
      await sleep(READY_POLL_MS);
    }
    if (ended) {
      await running;
      throw new Error(`${scene} ended without signalling that it was ready for the scene alongside it`);
    }
    // Both end before either's failure is reported, so neither is left running into the next scene; when both fail,
    // the scene alongside may be why this one did.
    const outcomes = await Promise.allSettled([running, alongside(running.then(() => {}, () => {}))]);
    const failures = outcomes.flatMap((outcome) => (outcome.status === "rejected" ? [outcome.reason] : []));
    if (failures.length === 1) throw failures[0];
    if (failures.length > 1) throw new AggregateError(failures, `${scene} and the scene alongside it failed`);
  }

  /** What the phone's clock reads now: the showcase moment the running scene started at, and the time since. */
  clockNow(): number {
    return SHOWCASE_NOW + (Date.now() - this.clockPinnedAt);
  }

  /** Pulls what the scenes left into the run's folder, with the recap clip made fit for the site. */
  collect(): void {
    this.device.pull(`${CAPTURE_DIRECTORY}/.`, this.options.out);
    if (this.ran.includes(this.scenes.recap)) {
      this.device.pull(RECAP_SHARE_IMAGE, join(this.options.out, "recap-share.png"));
      encodeForWeb(join(this.options.out, "recap.mp4"));
    }
  }

  /** Keeps what explains a failed run beside its captures. The device may be gone by now, so each part is optional. */
  saveDiagnostics(): void {
    try {
      writeFileSync(join(this.options.out, "logcat.txt"), this.device.adb("logcat", "-d"));
    } catch (error) {
      console.error(`the device log could not be saved: ${error}`);
    }
    try {
      this.device.pull(`${FAILURE_DIRECTORY}/.`, this.options.out);
    } catch {
      // The failure happened before any scene could leave a screenshot or report.
    }
    console.error(`the device log and any screenshots and reports of the failure are in ${this.options.out}`);
  }

  /** Shuts the emulator down unless the session keeps it; a failure to is reported without replacing another error. */
  async close(): Promise<void> {
    if (this.options.keep) return;
    await shutDown(this.device).catch((error) => console.error(`the emulator did not shut down: ${error}`));
  }

  /**
   * Installs the apps and restores the seed, and readies on-page translation when a scene translates and upscaling when
   * one upscales.
   */
  private async prepare(): Promise<void> {
    const device = this.device;
    useRealClock(device);
    device.shell(`settings put global device_name ${DEVICE_NAME}`);
    // The restore's burst of notifications would otherwise start the system's notification cooldown, whose notice comes
    // a moment after the restore's last notification and so after the scene that clears them has looked.
    device.shell("settings put system notification_cooldown_enabled 0");
    await timed("installing the apps", async () => {
      device.adb("install", "-r", this.options.appApk);
      // The seed restore scene waits for the notification the app posts once the restore is done.
      device.shell(`pm grant ${APP_ID} android.permission.POST_NOTIFICATIONS`);
      // Without it, the extension list opens with a banner asking for it.
      device.shell(`appops set ${APP_ID} REQUEST_INSTALL_PACKAGES allow`);
      device.adb("install", "-r", this.options.extensionApk);
      writeExtensionStore(this.options.served, this.options.extensionApk);
      device.adb("install", "-r", "-t", this.options.captureApk);
      if (this.scenes.translates) {
        await installOfflineTranslator(device);
        startOfflineTranslator(device);
      }
      if (this.scenes.enhances) await installMpvAddon(device, this.options.appApk, this.options.debugKeystore);
    });

    // The apps just installed keep the system busy for minutes, which slows the screens the seed restore taps through.
    await timed("waiting for the device to settle", () => awaitIdle(device));
    const seedUri = await this.pushShared(this.options.seed, SEED_NAME);
    // The restore keeps a series' expected next chapter only while it lies ahead of the restore's date, and works out
    // another from that date otherwise, so restored at the real time the Upcoming calendar and update intervals would
    // change with the day a run happens.
    pinShowcaseClock(device);
    await timed("restoring the seed", () => runInstrumentation(device, APP_ID, "SeedRestore", { seedUri }));
    if (this.scenes.translates) {
      // Text recognition is the slowest work a scene waits for, and the restore may have set the system to work again.
      // The app is left on More, whose mascot never stops moving, which alone would keep the device from ever settling.
      device.forceStop(APP_ID);
      await timed("waiting for the device to settle", () => awaitIdle(device));
      await timed("readying on-page translation", () =>
        atRealTime(device, () => runInstrumentation(device, APP_ID, "translation.TranslationSetup")),
      );
    }
    if (this.scenes.enhances) {
      await this.pushComparePicture();
      await timed("readying upscaling", () =>
        atRealTime(device, () => runInstrumentation(device, APP_ID, "enhancement.EnhancementSetup")),
      );
    }
    writePreferences(device, APP_ID, APP_PREFERENCES, {
      // Translation setup reads in incognito, which shows a banner over every screen.
      __APP_STATE_incognito_mode: false,
      // The benchmark build leaves the first-run guide out without finishing it, so screens that tell a first run from
      // an app set up, such as Restore backup offering Restore into, would take the phone for one still being set up.
      __APP_STATE_onboarding_complete: true,
    });
    editDatabase(device, APP_ID, APP_DATABASE, (database) => {
      // Every profile's library was last updated in full by the automatic update, which found what the seed holds.
      database
        .prepare(
          `INSERT OR REPLACE INTO library_update_runs(profile_id, started_at, finished_at, trigger, library_size)
           SELECT _id, :startedAt, :finishedAt, 'automatic',
               (SELECT count(*) FROM entries WHERE entries.profile_id = profiles._id AND favorite = 1)
           FROM profiles`,
        )
        .run({ startedAt: LIBRARY_UPDATED_AT - LIBRARY_UPDATE_DURATION_MS, finishedAt: LIBRARY_UPDATED_AT });
    });

    await freezeStatusBar(device);
  }

  private async pushComparePicture(): Promise<void> {
    const directory = mkdtempSync(join(tmpdir(), "katari-picture-"));
    try {
      const picture = join(directory, COMPARE_PICTURE_NAME);
      await writeComparePicture(this.options.served, picture);
      await this.pushShared(picture, COMPARE_PICTURE_NAME);
    } finally {
      rmSync(directory, { recursive: true, force: true });
    }
  }

  /**
   * Puts a file where the app's screens can open it, such as a backup for its restore screen: in shared storage as
   * [name], indexed by the media provider and owned by the app, which may then read it without a storage permission.
   */
  private async pushShared(file: string, name: string): Promise<string> {
    const device = this.device;
    const onDevice = `/sdcard/Download/${name}`;
    device.push(file, onDevice);
    device.shell(`content call --method scan_file --uri content://media/external/file --arg ${onDevice}`);
    // The provider indexes the file in the background, under its canonical path rather than /sdcard.
    let id: string | undefined;
    for (let attempt = 0; id === undefined && attempt < 40; attempt++) {
      if (attempt > 0) await sleep(250);
      const rows = device.shell(
        `content query --uri content://media/external/file --projection _id --where "_display_name='${name}'"`,
      );
      id = rows.match(/_id=(\d+)/)?.[1];
    }
    if (id === undefined) throw new Error(`The media provider did not index ${onDevice}`);
    device.shell(`content update --uri content://media/external/file/${id} --bind owner_package_name:s:${APP_ID}`);
    // The fragment names the file, which the restore screen shows and checks the extension of.
    return `content://media/external/file/${id}#${name}`;
  }
}

function reusedEmulator(): Device {
  if (!attachedSerials().includes(SHOWCASE_SERIAL)) throw new Error("--reuse-emulator needs a run's --keep-emulator first");
  return new Device(SHOWCASE_SERIAL);
}
