# Ordinary pages and property samples (wave 60)

Material to see how the three runtimes draw normal web pages, beside the scored WPT pages.

- `pages/`: 30 invented pages (shop, article, CV, mail, forms, Hebrew library, ...), written without looking at the renderer. `pages/support` holds their pictures.
- `gallery/*.json`: one sample per CSS property (430 can be seen in a still picture; the others carry the reason why not).
- `../wave60-gate/report/gallery-before.json`: verdict by eye per sample and platform before the wave (works / partly / broken).
- `../wave60-gate/report/gallery-after.json`: the same after the wave.
- `unseen/`: 144 samples for 144 of the properties, with other values, written at the end by writers who had seen neither the renderer nor `gallery/`, and their verdicts. Three show nothing in Chrome or cannot be judged.
- `scripts/`: the drawing scripts as used in the wave. They carry this machine's scratch folder; read them as a recipe:
  register the pages as section `css/ordinary-pages` in a throwaway tree (`addpages.sh`), web probe (`webpages.sh`), iPhone runtime on the Mac (`mac.sh`),
  hidden Android emulator (`droid.sh`), sheets (`pagesheet.py`, `galsheets.sh`). Every page is its own reference: Chrome draws the page itself.

These pages are not scored and add nothing to the corpus numbers.
