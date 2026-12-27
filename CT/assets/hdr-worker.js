/* Reads a lighting photograph away from the page's main thread, so nothing stutters while it loads.
   In: { id, url, envScale, reference }. Out: { id, width, height, half, scale } or { id, error }. */
import { prepareEnvironment } from "./vendor/rgbe-loader.js";
self.onmessage = async ({ data: { id, url, envScale, reference } }) => {
  try {
    const response = await fetch(url);
    if (!response.ok) throw new Error(`HTTP ${response.status}`);
    const parsed = prepareEnvironment(new Uint8Array(await response.arrayBuffer()), envScale, reference);
    self.postMessage({ id, ...parsed }, [parsed.half.buffer]);
  } catch (error) {
    self.postMessage({ id, error: error.message });
  }
};
