/**
 * Runs the UiAutomator classes of tools/showcase/capture against the Android app. Each scene leaves its stills and clips
 * in CAPTURE_DIRECTORY on the device, and a screenshot of whatever was on screen when it failed, with the app's and the
 * system's state at that moment, in FAILURE_DIRECTORY.
 */
import { setTimeout as sleep } from "node:timers/promises";
import type { Device } from "./adb.ts";

export const CAPTURE_PACKAGE = "app.katari.showcase.capture";
export const CAPTURE_DIRECTORY = "/data/local/tmp/showcase";
export const FAILURE_DIRECTORY = "/data/local/tmp/showcase-failures";
/** Where a scene with work alongside it signals that it is ready for that work (ShowcaseDevice.signalReady). */
const READY_SIGNAL = "/data/local/tmp/showcase-ready";
// Several times the slowest scene on a CI runner, which takes about three minutes.
const SCENE_TIMEOUT_MS = 15 * 60_000;
const READY_POLL_MS = 500;

export async function runInstrumentation(
  device: Device,
  appId: string,
  scene: string,
  args: Record<string, string> = {},
): Promise<void> {
  const extras = Object.entries({ targetAppId: appId, ...args }).flatMap(([name, value]) => ["-e", name, `'${value}'`]);
  const output = await device.adbAsync(
    SCENE_TIMEOUT_MS,
    "shell",
    "am",
    "instrument",
    "-w",
    ...extras,
    "-e",
    "class",
    `${CAPTURE_PACKAGE}.${scene}`,
    `${CAPTURE_PACKAGE}/androidx.test.runner.AndroidJUnitRunner`,
  );
  // Instrumentation exits with 0 whether or not its tests pass; only its summary tells.
  if (!/^OK \(\d+ tests?\)$/m.test(output)) throw new Error(`${scene} failed:\n${output}`);
}

/**
 * Starts [scene] with [run], and [alongside] beside it once the scene signals that it is ready for it, handing it the
 * scene's end, then waits for both. A scene that ends without signalling fails, having never had what it waited for.
 */
export async function runWithAlongside(
  device: Device,
  scene: string,
  run: () => Promise<void>,
  alongside: (ended: Promise<void>) => Promise<void>,
): Promise<void> {
  device.shell(`rm -f ${READY_SIGNAL}`);
  let ended = false;
  const running = run().finally(() => {
    ended = true;
  });
  while (!ended && !device.shell(`ls ${READY_SIGNAL} 2>/dev/null || true`).includes(READY_SIGNAL)) {
    await sleep(READY_POLL_MS);
  }
  if (ended) {
    await running;
    throw new Error(`${scene} ended without signalling that it was ready for what runs alongside it`);
  }
  // Both end before either's failure is reported, so neither is left running into the next scene; when both fail,
  // what ran alongside may be why the scene did.
  const outcomes = await Promise.allSettled([running, alongside(running.then(() => {}, () => {}))]);
  const failures = outcomes.flatMap((outcome) => (outcome.status === "rejected" ? [outcome.reason] : []));
  if (failures.length === 1) throw failures[0];
  if (failures.length > 1) throw new AggregateError(failures, `${scene} and what ran alongside it failed`);
}
