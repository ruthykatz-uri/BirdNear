// The app's own list of birds (species.txt): line n is score n of the models.
let loading;

export function loadSpecies() {
  loading ??= (async () => {
    const [list, photo] = await Promise.all(['species.txt', 'photo_species.txt']
      .map((name) => fetch(new URL(name, import.meta.url)).then((answer) => answer.text())));
    const lines = list.replace(/\r/g, '').replace(/\n$/, '').split('\n').map((line) => {
      const [code, scientific, en, he] = line.split('|');
      // Lines without a code are other sounds: people, dogs, engines.
      return code ? { code, scientific, en, he: he || '' } : null;
    });
    const photoLines = photo.replace(/\r/g, '').replace(/\n$/, '').split('\n')
      .map((line) => (line === '' ? -1 : Number(line)));
    const byCode = new Map(lines.filter(Boolean).map((bird) => [bird.code, bird]));
    return { lines, byCode, photoLines };
  })();
  return loading;
}
