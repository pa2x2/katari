/**
 * The mpv add-on, which plays the scenes that upscale video: the build the app was made with, from the libmpv release
 * the app checks for add-ons. The app loads only an add-on signed with its own key, and the release's is signed with
 * Katari's release key, so it is signed again with the debug key the benchmark build is signed with.
 */
import { mkdtempSync, readdirSync, readFileSync, rmSync, symlinkSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { cached } from "../../content/download-cache.ts";
import { localZip } from "../../content/zip-archive.ts";
import { run } from "../run-command.ts";
import type { Device } from "./adb.ts";

const RELEASES = "https://github.com/pa2x2/mpv-android/releases/download";
// The emulator's ABI.
const ABI = "x86_64";
const LOAD_ORDER = "assets/libmpv/load-order.json";
// What Android's build tools create every debug keystore with.
const DEBUG_KEY = ["--ks-pass", "pass:android", "--ks-key-alias", "androiddebugkey", "--key-pass", "pass:android"];

export async function installMpvAddon(device: Device, appApk: string, debugKeystore: string): Promise<void> {
  const { version } = JSON.parse(localZip(readFileSync(appApk)).read(LOAD_ORDER).toString("utf8"));
  const directory = mkdtempSync(join(tmpdir(), "katari-mpv-"));
  try {
    // apksigner and adb take only files named like packages, and the download cache names its files by a hash of
    // their URL.
    const released = join(directory, "released.apk");
    symlinkSync(await cached(`${RELEASES}/libmpv-${version}/katari-mpv-${ABI}-${version}.apk`), released);
    const signed = join(directory, "mpv.apk");
    run(apksigner(), ["sign", "--ks", debugKeystore, ...DEBUG_KEY, "--out", signed, released]);
    device.adb("install", "-r", signed);
  } finally {
    rmSync(directory, { recursive: true, force: true });
  }
}

/** apksigner of the newest build tools in the Android SDK. */
function apksigner(): string {
  const sdk = process.env.ANDROID_HOME ?? process.env.ANDROID_SDK_ROOT;
  if (sdk === undefined) throw new Error("Signing the mpv add-on needs ANDROID_HOME set to the Android SDK");
  const newest = readdirSync(join(sdk, "build-tools"))
    .toSorted((a, b) => a.localeCompare(b, "en", { numeric: true }))
    .at(-1);
  if (newest === undefined) throw new Error(`${sdk} has no build tools to sign the mpv add-on with`);
  return join(sdk, "build-tools", newest, "apksigner");
}
