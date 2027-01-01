# Screenshot plan

Phone: 8 images, portrait, 1080 x 1920 or larger, 9:16. Tablet: 4 images, landscape, 1920 x 1200 or larger. PNG or JPEG without transparency, at most 8 MB each. Use the dark theme and no brand names on drums. Use a debug build in flight mode so that no test ad is visible.

The first three images must work on their own, because many people look at no more.

| No. | Caption (en-US) | Screen and state to capture |
| --- | --- | --- |
| Phone 1 | Hit the drum. See its pitch. | Tuner after five clean hits on a 14 inch snare, high confidence, pitch in Hz and note visible |
| Phone 2 | Even out every lug | Lugs, 8-lug snare, batter head, half way round the star, current lug lit, "tighten" shown |
| Phone 3 | See the difference | Lugs, round finished, spread before and after in cents |
| Phone 4 | Plan the whole kit | Kit planner, 10, 12 and 16 inch toms with kick and snare, interval of a fourth |
| Phone 5 | Save your sound | Saved kit with five drums, one of them marked as drifted |
| Phone 6 | Read it from the drum | Tuner, large display in landscape, seen from a distance |
| Phone 7 | Learn it step by step | Lesson "Star pattern" with the drawing |
| Phone 8 | Keep steady time | Metronome playing at 96 BPM, accents on 1, eighth notes |
| Tablet 1 | Hit the drum. See its pitch. | Tuner, same state as phone 1 |
| Tablet 2 | Even out every lug | Lugs, same state as phone 2 |
| Tablet 3 | Plan the whole kit | Kit planner, same state as phone 4 |
| Tablet 4 | Keep steady time | Metronome, same state as phone 8 |

## Captions in the other languages

| No. | de | fr | es | pt-BR | it | ja |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | Schlagen. Ton ablesen. | Frappez. Lisez la note. | Golpea. Mira el tono. | Bata. Veja a nota. | Colpisci. Leggi la nota. | たたく。音程がわかる。 |
| 2 | Jede Schraube angleichen | Égalisez chaque tirant | Iguala cada tensor | Iguale cada parafuso | Uniforma ogni tirante | 全ボルトをそろえる |
| 3 | Den Unterschied sehen | Voyez la différence | Mira la diferencia | Veja a diferença | Guarda la differenza | 違いを目で確認 |
| 4 | Das ganze Set planen | Planifiez tout le kit | Planifica toda la batería | Planeje a bateria toda | Pianifica tutto il set | キット全体を計画 |
| 5 | Deinen Sound speichern | Gardez votre son | Guarda tu sonido | Salve o seu som | Salva il tuo suono | 自分の音を保存 |
| 6 | Von der Trommel aus lesbar | Lisible depuis le fût | Se lee desde la batería | Dá para ler da bateria | Leggibile dalla batteria | 離れても読める |
| 7 | Schritt für Schritt lernen | Apprenez pas à pas | Aprende paso a paso | Aprenda passo a passo | Impara passo dopo passo | 一歩ずつ学ぶ |
| 8 | Sicher im Takt | Gardez le tempo | Mantén el tempo | Mantenha o tempo | Tieni il tempo | テンポをキープ |

Use the app in the same language as the caption. `app/src/test/screenshots` holds rendered images of most of these states, made by `ScreenshotTest`. They are test images and show sample values, so take the store images from a real device or emulator.
