/**
 * The text recognition and upscaling models the app downloads, handed to it from the pipeline's download cache. The
 * app gives up on a model at the first error a site answers with, which has failed a whole run; the cache asks again,
 * and CI keeps it between runs.
 *
 * The app itself says which files it wants: it writes down every download it is asked for before it starts it, and
 * waits while the device is offline. The pipeline then puts each file where the app keeps an unfinished download, so
 * that once back online the app finds nothing left to fetch, checks the files' digests and installs them as its own.
 */
import { join } from "node:path/posix";
import { setTimeout as sleep } from "node:timers/promises";
import { cached } from "../../content/download-cache.ts";
import type { Device } from "./adb.ts";

/** The emulator's own Wi-Fi network. */
const WIFI = "AndroidWifi";
const CONNECT_TIMEOUT_MS = 60_000;
const CONNECT_RETRY_MS = 5_000;

/** The part this reads of what ModelArtifactStorage writes for each download. */
interface ModelDescriptor {
  files: { name: string; url: string }[];
}

/** Until [provideModels], every model the app is asked to download waits. */
export function holdModelDownloads(device: Device): void {
  device.shell("svc wifi disable");
}

/** Hands the app every model it waits to download, and lets it go on. */
export async function provideModels(device: Device, appId: string): Promise<void> {
  const models = `/data/data/${appId}/no_backup/model-artifacts`;
  const descriptors = device.shell(`find ${models} -name descriptor.json`).split("\n").filter(Boolean);
  if (descriptors.length === 0) throw new Error("The app waits for no model");
  for (const descriptor of descriptors) {
    const { files }: ModelDescriptor = JSON.parse(device.shell(`cat ${descriptor}`));
    for (const file of files) {
      const unfinished = `${join(descriptor, "..", file.name)}.part`;
      device.shell(`mkdir -p ${join(unfinished, "..")}`);
      device.push(await cached(file.url), unfinished);
    }
  }
  const owner = device.shell(`stat -c %u:%g /data/data/${appId}`).trim();
  device.shell(`chown -R ${owner} ${models}`);
  device.shell(`restorecon -R ${models}`);
  await reconnect(device);
}

/**
 * Android rejoins a network by itself only when it reached the internet through it before, which it decides by asking
 * Google's servers, so the network is joined by name, as a person would pick it.
 */
async function reconnect(device: Device): Promise<void> {
  device.shell("svc wifi enable");
  const deadline = Date.now() + CONNECT_TIMEOUT_MS;
  while (!device.shell("cmd wifi status").includes(`Wifi is connected to "${WIFI}"`)) {
    if (Date.now() > deadline) throw new Error(`The device did not rejoin ${WIFI}`);
    // Ignored while Wi-Fi is still turning on.
    device.shell(`cmd wifi connect-network ${WIFI} open`);
    await sleep(CONNECT_RETRY_MS);
  }
}
