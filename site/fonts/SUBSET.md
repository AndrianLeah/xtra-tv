# Font subsets

The four `.woff2` files are subsets of the app's fonts (`core/designsystem/src/main/res/font/*.ttf`),
made on 2026-12-16 by `.superpowers/landing/export_site.py` with:

```
python -m fontTools.subset <font>.ttf --flavor=woff2 --layout-features='*' \
  --unicodes=U+0000-017F,U+2000-206F,U+20A0-20CF,U+2190-21FF --output-file=<name>.woff2
```

That keeps Basic Latin, Latin-1, Latin Extended-A, general punctuation, currency symbols and arrows,
with every OpenType layout feature. The licences (SIL OFL) sit beside them.
