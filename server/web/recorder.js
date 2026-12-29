// AudioRecorder.java: the microphone, cut into pieces of 3 seconds at 48 kHz.
const RATE = 48_000;
const LENGTH = 3 * RATE;

const WORKLET = `registerProcessor('tap', class extends AudioWorkletProcessor {
  process(inputs) {
    if (inputs[0][0]) this.port.postMessage(inputs[0][0].slice());
    return true;
  }
});`;

async function to48k(samples, rate) {
  if (rate === RATE) {
    return samples;
  }
  const context = new OfflineAudioContext(1, Math.round((samples.length * RATE) / rate), RATE);
  const buffer = context.createBuffer(1, samples.length, rate);
  buffer.copyToChannel(samples, 0);
  const source = context.createBufferSource();
  source.buffer = buffer;
  source.connect(context.destination);
  source.start();
  return (await context.startRendering()).getChannelData(0);
}

/** 0 is close to silence, 1 is the loudest. */
export function level(samples) {
  let sum = 0;
  for (const x of samples) {
    sum += x * x;
  }
  const decibels = 20 * Math.log10(Math.max(Math.sqrt(sum / samples.length), 0.000001));
  return Math.min(1, Math.max(0, 1 + decibels / 60));
}

let context;
let ready;

/** Safari starts sound only straight from a tap, so this is called first. One is enough for all. */
export function unlock() {
  if (!context) {
    context = new AudioContext();
    const url = URL.createObjectURL(new Blob([WORKLET], { type: 'text/javascript' }));
    ready = context.audioWorklet.addModule(url).finally(() => URL.revokeObjectURL(url));
  }
  context.resume().catch((error) => console.warn(error));
}

/**
 * Call unlock() first. @returns a function that stops the recording.
 * onWindow gets each full piece; onEnd runs after maxWindows, or when stopped.
 */
export async function record({ maxWindows, onLevel, onWindow, onEnd }) {
  unlock();
  let stream;
  try {
    await ready;
    // The iPhone cleans up speech and removes birds with the noise. This turns that off.
    stream = await navigator.mediaDevices.getUserMedia({
      audio: { echoCancellation: false, noiseSuppression: false, autoGainControl: false },
    });
  } catch (error) {
    stream?.getTracks().forEach((track) => track.stop());
    throw error;
  }
  const size = 3 * context.sampleRate;
  let piece = new Float32Array(size);
  let filled = 0;
  let windows = 0;
  let stopped = false;
  let work = Promise.resolve();

  const stop = () => {
    if (stopped) {
      return;
    }
    stopped = true;
    stream.getTracks().forEach((track) => track.stop());
    source.disconnect();
    tap.disconnect();
    tap.port.onmessage = null;
    // After the pieces that are still being worked on.
    work = work.then(() => onEnd?.());
  };

  const tap = new AudioWorkletNode(context, 'tap', { numberOfOutputs: 1 });
  tap.port.onmessage = ({ data }) => {
    if (stopped) {
      return;
    }
    onLevel?.(level(data));
    const take = data.subarray(0, size - filled);
    piece.set(take, filled);
    filled += take.length;
    if (filled < size) {
      return;
    }
    const full = piece;
    piece = new Float32Array(size);
    piece.set(data.subarray(take.length));
    filled = data.length - take.length;
    work = work.then(async () => {
      const sound = await to48k(full, context.sampleRate);
      await onWindow(sound.length === LENGTH ? sound : sound.slice(0, LENGTH), stop);
    }).catch((error) => console.warn(error));
    if (++windows >= maxWindows) {
      stop();
    }
  };
  const source = context.createMediaStreamSource(stream);
  source.connect(tap);
  // Some browsers run the tap only when it leads somewhere. It plays nothing.
  tap.connect(context.destination);
  return stop;
}
