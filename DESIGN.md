# Voktalk design guide

Read this before you change anything a user can see. It says how the app should look and behave. If code and this
guide disagree, follow the guide and fix the code, or update the guide in the same change.

## The idea

Voktalk is a warm evening room where people talk, sing and play together. The screen stays quiet so that voices and
faces stand out. Most people use it on a mid-range Android phone, often with one hand, in Hindi and English.

1. **One main action per screen.** It is coral, and nothing else competes with it.
2. **Calm surfaces.** Depth comes from slightly lighter fills, never from borders, glows or gradients.
3. **Simple words.** If a 12 year old would not understand a label, rewrite it.
4. **Nothing is lost.** Never remove a feature or hide an action to make a screen look cleaner without asking the owner.

## Where things live

All paths start at `app/src/main/java/com/example/ui/`.

| What | File |
|---|---|
| Colours, light and dark | `theme/Color.kt` |
| Text styles | `theme/Type.kt` |
| Corners | `theme/Shape.kt` |
| Page and sheet parts: top bar, tabs, search, buttons, chips, notices, confirm, sheets, report form | `components/VdaaPageParts.kt` |
| Main button, avatar, room card, live badge | `components/VdaaComponents.kt` |
| Card, section title, loading placeholders, empty card | `components/VdaaStudioPrimitives.kt` |
| Setting rows and groups | `components/SettingsRows.kt` |
| Actions on a person, volume of a person | `components/PersonActions.kt` |
| Bottom navigation | `components/VdaaNavigation.kt` |
| Call buttons | `components/CallControls.kt` |

## Colour

Use the names below. Never write `Color(0x…)` in a screen. Every name works in light and dark mode by itself.

| Name | Use it for | Do not use it for |
|---|---|---|
| `VdaaMidnight` | Page background | Cards |
| `VdaaSurface` | Cards on a page, sheets | |
| `VdaaSurfaceElevated` | Fields, quiet buttons, cards on a sheet | |
| `VdaaSurfaceHighest` | The selected part of a tab, icon tiles, small pills on a card | Large areas |
| `VdaaAccent` + `VdaaOnAccent` | The main action, selected chips, links, switches that are on | Decoration, headings, plain numbers |
| `VdaaAccentContainer` | A soft coral fill behind coral text | |
| `VdaaGreen` | Live audio, speaking, online, success | Buttons |
| `VdaaGold` + `VdaaGoldContainer` | Coins, premium, rewards, moderation notices | General highlights |
| `VdaaError` + `VdaaErrorContainer` | Block, report, remove, delete, errors | Closing or going back |
| `VdaaTextPrimary` / `Secondary` / `Muted` | Main text / supporting text / placeholders | |
| `VdaaInkDeep`, `VdaaLiveOnInk` | Video and call stages, which are dark in both modes | Normal pages |

The values behind the main names, for mockups and store pictures only:

| Name | Dark | Light |
|---|---|---|
| `VdaaMidnight` | `#15111F` | `#F8F5FB` |
| `VdaaSurface` | `#211B2F` | `#FFFFFF` |
| `VdaaSurfaceElevated` | `#2E2640` | `#F0EAF6` |
| `VdaaSurfaceHighest` | `#3A3150` | `#E4DBEE` |
| `VdaaAccent` | `#FF8F66` | `#B93C0B` |
| `VdaaGreen` | `#5FE0B0` | `#08735A` |
| `VdaaGold` | `#F2C14E` | `#855600` |
| `VdaaError` | `#FF7D8E` | `#C01F3C` |
| `VdaaTextPrimary` | `#F7F3FB` | `#1E1730` |
| `VdaaTextSecondary` | `#B9AFCB` | `#574C6B` |

Text needs a contrast of at least 4.5 to 1. Colour never carries meaning alone: add an icon or a word.

## Text

Headings use Space Grotesk and everything else uses Plus Jakarta Sans. Both come from `MaterialTheme.typography`, so
never set `fontSize` or `fontFamily` yourself. Nothing is smaller than 12sp.

| Style | Use |
|---|---|
| `headlineLarge` 26sp | A person's name on their profile, the greeting on Home |
| `headlineSmall` 20sp | Title of a sheet |
| `titleLarge` 18sp | Title in the top bar, big numbers |
| `titleMedium` 16sp | Names in lists, section titles, main buttons |
| `bodyLarge` 16sp | Settings, longer reading |
| `bodyMedium` 14sp | Descriptions |
| `bodySmall` 12sp | One line under a name |
| `labelLarge` 14sp | Buttons and chips |

Numbers that change use `fontFeatureSettings = "tnum"` so they do not jump.

## Shape and space

- Corners come from `VdaaCorners`: `small` 8 for tags, `medium` 12 for fields and tiles, `large` 16 for cards,
  `extraLarge` 24 for sheets and hero cards, `pill` for buttons, chips and search.
- Use steps of 4dp. Page sides 16. Inside a card 12 to 16. Between cards in a list 8. Between sections 16 to 24.
- Anything you can tap is at least 48dp high. Pills that sit side by side in a group may be 40dp with 8dp between them.
- No borders and no shadows on cards or buttons. A thin border is allowed only to show focus or selection.
- Content is at most 720dp wide on tablets.

## Parts to use

Check this list first. Build something new only when nothing here fits, then put it in `VdaaPageParts.kt` and add it here.

| Need | Use |
|---|---|
| Header of a page | `VdaaTopBar` |
| Two to four views of one page | `VdaaSegmentedTabs` |
| Search in a list | `VdaaSearchField`, shown when the list has more than 8 items |
| Text field | `OutlinedTextField` with `vdaaFieldColors()` and `VdaaCorners.medium` |
| Main action | `VdaaPrimaryButton` |
| Any other action | `VdaaTonalButton`, with `danger = true` for block, remove and delete |
| Actions on a person | `PersonActionPill` inside a `FlowRow` |
| Pick one of a few | `VdaaChoiceChip`. A `FilterChip` with its own content takes `vdaaChipColors()`, a pill shape and no border |
| Settings | `SettingsGroup` with `SettingsRow`, `SettingsSwitchRow` or `SettingsChoiceRow` |
| Quick actions or a picker over a screen | `VdaaBottomSheet` |
| "Are you sure?" | `VdaaConfirmDialog` |
| Something the user should know | `VdaaNotice` |
| Report someone | `VdaaReportForm` with `PersonReportReasons` |
| A person at the top of a sheet | `PersonHeader` |
| A face | `AvatarBubble` |
| Level, streak, XP | `VdaaStatRow` |
| Empty list | `VdaaEmptyList`, or `VdaaEmptyStateCard` inside a page with other content |
| Loading list | `VdaaFeedSkeletonList` or `VdaaShimmerBox`, not a spinner on an empty page |

Do not use `OutlinedButton`, `TabRow` or a long `AlertDialog` in new code.

## Which container

- **Page**: anything with a list, a form or its own back button. Followers, notifications and edit profile are pages.
- **Sheet**: quick actions on something you can still see behind it. Seat actions, gifts, sound and games are sheets.
- **Dialog**: one question with two answers.

## Behaviour

- Ask before block, unfollow, delete and leaving a room you host. Do not ask before things that are easy to undo.
- Every tap shows a result within 100 ms: a pressed state, a changed label or a loading state.
- Ask for the microphone when the user first wants to talk, not when the app opens, and say why.
- Every list has a loading, empty and error state. An empty state says what to do next.
- A person can be opened, muted and reported from everywhere their name appears.
- In the room, all 10 seats, the player and the last messages stay visible while someone types. On a phone shorter than
  700 dp the video takes the place of the seats until the keyboard closes.
- "Mute for me" affects only this phone. "Turn mic off" affects everyone. Never mix the two words.

## Words

- Sentence case everywhere: "Add friend", not "Add Friend" or "ADD FRIEND".
- A button says what happens: "Unfollow", not "OK" or "Confirm".
- No internal names in front of users. Say "safety team", not "BIG BOSS Safety Admins". Say "server", never "Jitsi".
- No emoji in labels. Emoji belong to gifts, reactions and messages. Use a rounded Material icon in the UI.
- Use the same word for the same thing: room, seat, on stage, listening, host, admin, member, friend, follow.
- Do not promise what the code does not do.

## Accessibility

- Every icon that can be tapped has a `contentDescription` that says the action. Decorative icons use `null`.
- Use `selectable`, `toggleable` and a `Role` so that TalkBack reads the state.
- Check the screen with the phone's font size at 200%. Text may wrap, but it must not be cut off.
- Motion is short (120 to 220 ms) and never needed to understand something.

## Before you finish

1. The screen looks right in light **and** dark mode, and on a narrow phone (320dp).
2. No feature, `testTag` or `contentDescription` was lost.
3. No new `Color(0x…)`, `fontSize`, `OutlinedButton` or `BorderStroke` in a screen. `DesignGuideTest` checks this.
4. New words follow the rules above.
5. This guide is updated if you added or changed a shared part.

## Google Play rules we must keep

Google can remove the app when one of these is missing. `PlayPolicyTest` checks part of this.

- The sign-in page shows the 18+ limit and links to the terms and the privacy policy.
- Every person, caller and private message can be reported, and every person can be blocked.
- No in-app browser that friends share. It could open adult sites and we removed it for that reason.
- The pages in `public` match the app: privacy, terms, child safety and delete account.
- When a feature stores something new, update the privacy policy in the app, the page in `public` and the Data safety form.
- YouTube: nothing of ours sits on top of the player, it is at least 200 by 200 dp, and it does not play while it is
  hidden or the app is in the background. Controls go in one line below it. `RoomYouTubeStageTest` checks this.
- Voice needs a visible notification while it runs in the background. Screen sharing starts only from the user's tap.

## Still in the old style

These parts work but do not follow the guide yet. Bring them over when you touch them:
the super admin panels, the editor for Learn lessons, and the entrance banner for the super admin.
The lounge cards are not reachable from any screen.
The app also still asks for the microphone right after sign-in.
