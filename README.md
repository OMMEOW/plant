# Pot Pals

A native Android app (Kotlin, Jetpack Compose) for people aged 45 to 55 with a small balcony garden.
Every plant becomes a character with its own personality.

![Dashboard](docs/dashboard.png)

## Run it
Open this folder in Android Studio and press Run, or `./gradlew installDebug` with JDK 17 or 21.
Needs Android 8 or newer.

## What the MVP does
1. **Add a plant** in three steps: which plant, its name and age, when it last had water.
2. **Meet it**: the pot drops in, leaves pop out, it wakes up and introduces itself.
3. **Dashboard**: two columns, four cards on screen, each with name, personality, age and next watering. Thirsty plants come first.
4. **Water or feed** with one tap, and Undo for mistakes.
5. **Your own plant as a cartoon**: for "Something else", type the plant and add a photo. It becomes a drawing in a cartoon pot.
6. **Families**: group two or more plants of the same kind on one card and water the thirsty ones together.
7. **One reminder a day**, only when something is due, in the morning, at midday or in the evening.

No account and no internet. The garden is stored on the phone and included in Android's own backup.

## Design
**Mood:** a friendly sketchbook on a sunny windowsill. Colour sits slightly off the outline, as if filled in by marker, and lines wobble like hand-drawn animation.

| Colour | Hex | Used for |
|---|---|---|
| Plum ink | `#3A2F55` | All text and outlines |
| Soft mint | `#EDF7F1` | Page background |
| Morning sky | `#CFE6FA` | Dashboard header |
| Butter | `#FFE08A` | Main action |
| Water blue | `#A9D6F5` | Watering |
| Mint | `#BFE8C5` | Chosen, feeding |
| Blush, lilac, peach, aqua | see `Theme.kt`, `PlantArt.kt` | Personalities |

**Type:** Grandstander for headings; Atkinson Hyperlegible, designed for low vision, for reading. Text starts at 18sp and follows the phone's text-size setting.

**Ease of use:** dark ink on every pastel, main buttons 60dp tall, icons always paired with words, no hidden gestures. Animation stops if the phone's animations are off.

**Personalities:** Cheerleader, Dreamer, Star, Shy One, Dancer, Thinker, Explorer, Joker. Each has its own pot colour, face, idle movement and lines. The first eight plants all get different ones. Thirsty plants droop and look worried, but never die or scold.

## Where things are
`Plant.kt` species, personalities, care rules · `PlantArt.kt` drawing · `PlantCharacter.kt` animation ·
`Cartoon.kt` photo to cartoon · `PhotoStep.kt` framing the photo · `FamilyScreens.kt` families · `GardenStore.kt` storage · `Reminders.kt` daily reminder · `*Screen.kt` screens

## Photo to cartoon: what to expect
It runs on the phone with plain image processing, not AI, so it is private, free and works offline.
It finds leaves by colour, so a plain wall behind the plant works well. A leafy garden behind it, or pale
flowers against a bright window, can confuse it; the preview lets people adjust or retry.
Better cutouts would need an AI model on the phone, or an online service that receives the photo.

## Day and night
The dashboard sky follows the phone's clock. The sun crosses from 6 am to 7 pm, then the moon takes over and
the plants sleep. Tapping or watering a plant wakes it for a moment. The times are fixed in `Sky.kt`, not
taken from the local sunrise, which would need the phone's location.

## Next
1. **Try it with 5 people aged 45 to 55.** Can they add and water a plant without help?
2. **One soil moisture sensor** (for example ESP32 over Bluetooth). `Plant.daysToWater` is the only place that decides when a plant is thirsty, so a reading would replace the day count there. Pairing, a reading history and battery warnings are new work.
3. Later: light and temperature, plant photos, sharing care with family, automatic watering.

Watering intervals are general starting points, not measured advice; season, pot size and light all change them.
# plant
