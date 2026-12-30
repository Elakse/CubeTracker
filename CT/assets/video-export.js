/* Exporting a recording (window.CTVideoExport): the solve's time and the QBo logo become part of the picture,
   frame by frame, so there is no clean copy underneath to recover. This is the only way out of the app for a
   recording: when it cannot be done, it fails, and never hands over the original.

     burn(src, { time, progress(0…1), signal }) -> Promise<{ blob, extension }>
     paint(context, width, height, time)          the mark alone

   It plays the recording once, at its own speed, so it takes as long as the recording lasts. */
(function (root) {
  "use strict";
  const KINDS = ["video/mp4;codecs=avc1.640028", "video/mp4;codecs=avc1.42E01F", "video/webm;codecs=vp9", "video/webm;codecs=vp8", "video/webm"];
  /* The logo of assets/logo/qbo-logo.svg: 666 by 274, its corner at -100, -100. */
  const LOGO = "M122.0 25.0C135.4 19.9 147.7 17.0 155.2 19.2C159.1 20.4 163.3 22.9 165 26.8C169.2 36.2 175.5 133.8 173.6 146.4C172.5 153.5 169.6 159.2 164.4 164.4C159.2 169.6 153.5 172.5 146.4 173.6C133.8 175.5 36.2 169.2 26.8 165C22.9 163.3 20.4 159.1 19.2 155.2C17.0 147.7 19.9 135.4 25.0 122.0H80A42 42 0 0 0 122 80ZM-80-100H80A20 20 0 0 1 100-80V80A20 20 0 0 1 80 100H-80A20 20 0 0 1-100 80V-80A20 20 0 0 1-80-100ZM212.4 -100H325.4Q335.3 -100 343.9 -95Q352.5 -90.1 357.4 -81.5Q362.4 -72.9 362.4 -63V-28Q362.4 -22.5 360.8 -17.2Q359.2 -12 356.1 -7.4Q355.6 -6.5 355.5 -5.5Q355.4 -4.5 355.8 -3.5Q356.3 -2.6 357.1 -2Q364.3 3.3 368.4 11.2Q372.4 19.1 372.4 28V63Q372.4 72.9 367.4 81.5Q362.5 90.1 353.9 95Q345.3 100 335.4 100H212.4Q208.7 100 205.4 98.1Q202.2 96.2 200.3 93Q198.4 89.8 198.4 86V-86Q198.4 -89.8 200.3 -93Q202.2 -96.2 205.4 -98.1Q208.7 -100 212.4 -100ZM262.4 -60H300.4Q304.1 -60 307.4 -58.1Q310.6 -56.2 312.5 -53Q314.4 -49.8 314.4 -46V-34Q314.4 -30.2 312.5 -27Q310.6 -23.8 307.4 -21.9Q304.1 -20 300.4 -20H262.4Q258.6 -20 255.4 -21.9Q252.2 -23.8 250.3 -27Q248.4 -30.2 248.4 -34V-46Q248.4 -49.8 250.3 -53Q252.2 -56.2 255.4 -58.1Q258.6 -60 262.4 -60ZM262.4 20H308.4Q312.1 20 315.4 21.9Q318.6 23.8 320.5 27Q322.4 30.2 322.4 34V46Q322.4 49.8 320.5 53Q318.6 56.2 315.4 58.1Q312.1 60 308.4 60H262.4Q258.6 60 255.4 58.1Q252.2 56.2 250.3 53Q248.4 49.8 248.4 46V34Q248.4 30.2 250.3 27Q252.2 23.8 255.4 21.9Q258.6 20 262.4 20ZM434.4 -54H530.4Q539.8 -54 547.9 -49.3Q556 -44.6 560.7 -36.5Q565.4 -28.4 565.4 -19V65Q565.4 74.4 560.7 82.5Q556 90.6 547.9 95.3Q539.8 100 530.4 100H434.4Q425 100 416.9 95.3Q408.8 90.6 404.1 82.5Q399.4 74.4 399.4 65V-19Q399.4 -28.4 404.1 -36.5Q408.8 -44.6 416.9 -49.3Q425 -54 434.4 -54ZM465.4 -11H499.4Q503.7 -11 507.4 -8.9Q511.1 -6.7 513.3 -3Q515.4 0.7 515.4 5V41Q515.4 45.3 513.3 49Q511.1 52.7 507.4 54.9Q503.7 57 499.4 57H465.4Q461.1 57 457.4 54.9Q453.7 52.7 451.5 49Q449.4 45.3 449.4 41V5Q449.4 0.7 451.5 -3Q453.7 -6.7 457.4 -8.9Q461.1 -11 465.4 -11Z", BOX = { x: -100, y: -100, width: 666, height: 274 };
  let shape;
  function paint(g, width, height, time) {
    const unit = width / 100, size = 6.4 * unit, margin = 3.4 * unit, scale = 8.4 * unit / BOX.width, foot = height - margin;
    g.save();
    g.globalAlpha = .82; g.fillStyle = "#fff"; g.shadowColor = "rgba(0,0,0,.45)"; g.shadowBlur = .7 * unit;
    g.font = `600 ${size}px Inter, system-ui, sans-serif`; g.textBaseline = "alphabetic"; g.letterSpacing = `${-.04 * size}px`;
    g.fillText(time, margin, foot);
    // The logo stands beside the figures, centred on their height.
    g.translate(margin + g.measureText(time).width + 1.5 * unit, foot - size * .363 - BOX.height * scale / 2); g.scale(scale, scale); g.translate(-BOX.x, -BOX.y);
    g.fill(shape ||= new Path2D(LOGO), "evenodd");
    g.restore();
  }
  async function burn(src, { time, progress = () => {}, signal } = {}) {
    const type = root.MediaRecorder && KINDS.find((kind) => MediaRecorder.isTypeSupported(kind));
    if (!type || !("requestVideoFrameCallback" in HTMLVideoElement.prototype)) throw new Error("This browser cannot export videos. Try Chrome or Edge.");
    const video = document.createElement("video"), canvas = document.createElement("canvas");
    video.muted = true; video.playsInline = true; video.preload = "auto"; video.src = src;
    const cleanup = [];
    try {
      await root.document.fonts?.load("600 40px Inter");
      await new Promise((resolve, reject) => { video.onloadeddata = resolve; video.onerror = () => reject(new Error("The recording could not be read.")); });
      canvas.width = video.videoWidth; canvas.height = video.videoHeight;
      const g = canvas.getContext("2d", { alpha: false }), stream = canvas.captureStream(0), [track] = stream.getVideoTracks(), parts = [];
      const recorder = new MediaRecorder(stream, { mimeType: type, videoBitsPerSecond: Math.max(6e6, canvas.width * canvas.height * 6) });
      recorder.ondataavailable = (event) => event.data.size && parts.push(event.data);
      const length = Number.isFinite(video.duration) ? video.duration : 0;
      const frame = () => { g.drawImage(video, 0, 0, canvas.width, canvas.height); paint(g, canvas.width, canvas.height, time); track.requestFrame(); };
      await new Promise((resolve, reject) => {
        const next = () => { frame(); progress(length ? Math.min(1, video.currentTime / length) : 0); if (!video.ended) video.requestVideoFrameCallback(next); };
        // A hidden page gets no frames: wait for the person instead of recording a frozen picture.
        const wait = () => { if (root.document.hidden) { video.pause(); if (recorder.state === "recording") recorder.pause(); } else { if (recorder.state === "paused") recorder.resume(); video.play().catch(reject); } };
        root.document.addEventListener("visibilitychange", wait); cleanup.push(() => root.document.removeEventListener("visibilitychange", wait));
        signal?.addEventListener("abort", () => reject(new DOMException("Cancelled", "AbortError")), { once: true });
        recorder.onerror = () => reject(new Error("The video could not be exported."));
        video.onerror = () => reject(new Error("The recording could not be read."));
        recorder.onstop = resolve;
        video.onended = () => { frame(); setTimeout(() => recorder.state !== "inactive" && recorder.stop(), 60); };
        cleanup.push(() => { if (recorder.state !== "inactive") { recorder.onstop = null; recorder.stop(); } });
        frame(); recorder.start(1000); video.requestVideoFrameCallback(next); video.play().catch(reject);
      });
      const blob = new Blob(parts, { type: type.split(";")[0] });
      if (!blob.size) throw new Error("The video could not be exported.");
      return { blob, extension: type.includes("mp4") ? "mp4" : "webm" };
    } finally { cleanup.forEach((job) => job()); video.removeAttribute("src"); video.load(); }
  }
  root.CTVideoExport = { burn, paint };
})(globalThis);
