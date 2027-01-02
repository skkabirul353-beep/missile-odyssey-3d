# Theme palette specification

Nine colour themes, each with a light and a dark side. A percentage after a colour is its opacity.

**The ten choices of the concept:** Classic Light and Classic Dark are the two sides of Classic Blue. The other eight are themes of
their own: Aurora Violet, Ocean Blue, Sunset Rose, Emerald Dream, Arctic Ice, Cosmic Indigo, Graphite Luxe and Custom.

| Theme | Character |
|---|---|
| Classic Blue | The familiar look of the app: cool, neutral, blue accent |
| Aurora Violet | Violet and blue with a touch of pink |
| Ocean Blue | Sky blue and turquoise |
| Sunset Rose | Rose with peach |
| Emerald Dream | Green with mint |
| Arctic Ice | Pale ice blue, the clearest glass |
| Cosmic Indigo | Indigo and violet, very deep in the dark |
| Graphite Luxe | Neutral gray; the tool icons are calmer too |
| Custom | Colours chosen by the user |

The tables are printed by `GlassContrastTest.tokensForTheDocumentation` from the running code. “Gradient lights” are, in order, at the
upper right, left, lower right and lower left. Hero card, main button and glass run from the first to the last colour.

## Fixed in every theme

| Role | Light | Dark |
|---|---|---|
| Error | `#B42318` | `#FFB4A9` |
| Success | `#056B40` | `#5FD9A0` |
| Warning | `#8A4A08` | `#FFC978` |
| Favorite | `#B86E00` | `#FFC24D` |

## Tokens

The values of Custom are its defaults.

### Classic Blue

| Token | Light | Dark |
|---|---|---|
| Background, top to bottom | #FAFBFE · #F2F5FB · #E9EEF7 | #0F1A33 · #0B1427 · #080F1E |
| Gradient lights | #A9C8FF 62% · #CDC6FF 46% · #AEE0F5 50% · #FFDCC8 28% | #1F5BD0 45% · #4A35B0 31% · #0F6E8C 31% · #2A4FA8 18% |
| Primary accent | #0143C3 | #C8DBFD |
| Secondary accent | #005185 | #BCDEFD |
| Text, second text | #161C25 · #4A505B | #F2F7FF · #D3DAE8 |
| Solid surface | #F4F8FF · #FFFFFF | #11161F · #1A2029 |
| Card glass: sheen, body, end | #FFFFFF 82% · #F7FAFF 60% · #F7FAFF 42% | #C4D8FE 16% · #ADC2EA 11% · #9DB1D9 8% |
| Floating glass | #FFFFFF 97% · #F7FAFF 91% · #F7FAFF 87% | #364053 96% · #293345 91% · #1D2637 91% |
| Blurred glass | #FFFFFF 76% · #F7FAFF 62% · #F7FAFF 50% | #424C5F 64% · #2C3547 63% · #1B2435 57% |
| Sheet | #F7FAFF 71% | #1B2435 74% |
| Border: lit, middle, shade | #FFFFFF · #FFFFFF 55% · #8396BC 24% | #E5EEFF 44% · #CDDDFE 13% · #B2C7F0 9% |
| Shadow | #364768 11% · #324263 20% | #000000 22% · #000000 42% |
| Chosen: fill, text | #427FF6 17% · #003AB4 | #5B93FF 28% · #E5EEFE |
| Main button, its text | #0275C3 · #0E4ECF · #FFFFFF | #B2D8FE · #91B7FC · #072054 |
| Hero card | #2868EA · #0564A3 | #1959DA · #004C7E |
| Create, edit, manage | #4F88F6 · #DD6A32 · #0099B0 | #4F88F6 · #DD6A32 · #0099B0 |
| Security, enhance, advanced | #159F70 · #8F76FD · #E158A9 | #159F70 · #8F76FD · #E158A9 |

### Aurora Violet

| Token | Light | Dark |
|---|---|---|
| Background, top to bottom | #FBF8FF · #F3EEFF · #E8E6FF | #1A1038 · #150D30 · #0D0A24 |
| Gradient lights | #B79CFF 74% · #8DB2FF 60% · #F2B5EE 50% · #A5D8FF 45% | #7B3FF2 44% · #2F62F0 40% · #C23FC0 25% · #2A8BD8 22% |
| Primary accent | #5200BD | #D7D3FF |
| Secondary accent | #1831AF | #CBDAFE |
| Text, second text | #1B1A25 · #42414D | #F3F3FC · #D7D6E4 |
| Solid surface | #F8F7FF · #FFFFFF | #15141E · #1F1E29 |
| Card glass: sheen, body, end | #FFFFFF 82% · #FAF9FF 60% · #FAF9FF 42% | #DBD1FF 16% · #C6BAEF 11% · #B5A9DE 8% |
| Floating glass | #FFFFFF 97% · #FAF9FF 91% · #FAF9FF 87% | #423D51 96% · #343043 91% · #282336 91% |
| Blurred glass | #FFFFFF 76% · #FAF9FF 62% · #FAF9FF 50% | #4D495D 64% · #373246 63% · #252134 57% |
| Sheet | #FAF9FF 71% | #252134 74% |
| Border: lit, middle, shade | #FFFFFF · #FFFFFF 55% · #9A90B9 24% | #EFEBFE 44% · #E0D8FF 13% · #CBBFF5 9% |
| Shadow | #4A4165 11% · #463D60 20% | #000000 22% · #000000 42% |
| Chosen: fill, text | #8A6DF6 17% · #4917A5 | #9984FB 28% · #EAE9FE |
| Main button, its text | #585CFD · #6631D9 · #FFFFFF | #C9D3FE · #B6ACFF · #271952 |
| Hero card | #7B4FF5 · #2A4FE8 | #6F3EE5 · #1930CB |
| Create, edit, manage | #9176FD · #DD6A32 · #0099B0 | #9176FD · #DD6A32 · #0099B0 |
| Security, enhance, advanced | #159F70 · #4987FF · #E158A9 | #159F70 · #4987FF · #E158A9 |

### Ocean Blue

| Token | Light | Dark |
|---|---|---|
| Background, top to bottom | #F3FBFF · #E6F5FC · #D9EEF8 | #06203A · #05182D · #041022 |
| Gradient lights | #7CCBFF 68% · #7FE6E8 60% · #9CB9FF 48% · #B5F0E0 40% | #0A6FD0 31% · #0BA3B8 24% · #2347B8 22% · #0C8F86 16% |
| Primary accent | #084E83 | #BEDDFE |
| Secondary accent | #09535D | #73EBFD |
| Text, second text | #141C24 · #434C56 | #F0F7FE · #D0DBE7 |
| Solid surface | #F3F9FF · #FFFFFF | #0E161E · #182029 |
| Card glass: sheen, body, end | #FFFFFF 82% · #F3FBFF 60% · #F3FBFF 42% | #ABDFF7 16% · #95C8E0 11% · #85B8CF 8% |
| Floating glass | #FFFFFF 97% · #F3FBFF 91% · #F3FBFF 87% | #2B434E 96% · #1E3640 91% · #112933 91% |
| Blurred glass | #FFFFFF 76% · #F3FBFF 62% · #F3FBFF 50% | #364F5A 64% · #203842 63% · #0F2630 57% |
| Sheet | #F3FBFF 71% | #0F2630 74% |
| Border: lit, middle, shade | #FFFFFF · #FFFFFF 55% · #6D9CB2 24% | #D8F2FF 44% · #B0E4FD 13% · #9ACEE6 9% |
| Shadow | #1D4C5F 11% · #17475A 20% | #000000 22% · #000000 42% |
| Chosen: fill, text | #2588DA 17% · #00497E | #3C9AEE 28% · #DCEDFF |
| Main button, its text | #177AA7 · #005C9D · #FFFFFF | #A5DCFC · #78BBFD · #002547 |
| Hero card | #0074C4 · #136A76 | #0066AE · #07515A |
| Create, edit, manage | #2F90E3 · #DD6A32 · #0099B0 | #2F90E3 · #DD6A32 · #0099B0 |
| Security, enhance, advanced | #159F70 · #857BF6 · #E158A9 | #159F70 · #857BF6 · #E158A9 |

### Sunset Rose

| Token | Light | Dark |
|---|---|---|
| Background, top to bottom | #FFF9F6 · #FFF0EC · #FCE4E4 | #2E1420 · #24101C · #180A14 |
| Gradient lights | #FFB59A 68% · #FFA8C0 62% · #FFD9A0 50% · #D9B8FF 40% | #D1466A 32% · #E0703C 24% · #7E3FA8 25% · #B23A5E 18% |
| Primary accent | #960C3E | #FFCED5 |
| Secondary accent | #862F00 | #FDD0BF |
| Text, second text | #25181A · #56484A | #FCF1F2 · #E8D6D8 |
| Solid surface | #FFF6F7 · #FFFFFF | #1E1214 · #291C1E |
| Card glass: sheen, body, end | #FFFFFF 82% · #FFF8F8 60% · #FFF8F8 42% | #FDCBCB 16% · #E9B4B4 11% · #D8A4A4 8% |
| Floating glass | #FFFFFF 97% · #FFF8F8 91% · #FFF8F8 87% | #523A3A 96% · #442C2D 91% · #362020 91% |
| Blurred glass | #FFFFFF 76% · #FFF8F8 62% · #FFF8F8 50% | #5E4545 64% · #462F2F 63% · #341E1E 57% |
| Sheet | #FFF8F8 71% | #341E1E 74% |
| Border: lit, middle, shade | #FFFFFF · #FFFFFF 55% · #BB8A8A 24% | #FEE9E9 44% · #FDD3D3 13% · #EFB9B9 9% |
| Shadow | #653B3C 11% · #603638 20% | #000000 22% · #000000 42% |
| Chosen: fill, text | #E14F74 17% · #90003A | #F16887 28% · #FEE5E8 |
| Main button, its text | #CE3C43 · #AD184B · #FFFFFF | #FDC8C4 · #FB9AAB · #4B061D |
| Hero card | #CA3961 · #B82916 | #B92854 · #950E00 |
| Create, edit, manage | #EA587C · #DD6A32 · #0099B0 | #EA587C · #DD6A32 · #0099B0 |
| Security, enhance, advanced | #4A9C57 · #A86BFD · #4987FF | #4A9C57 · #A86BFD · #4987FF |

### Emerald Dream

| Token | Light | Dark |
|---|---|---|
| Background, top to bottom | #F4FDF8 · #E7F8F0 · #DAF1E9 | #06261F · #051D19 · #041412 |
| Gradient lights | #86E3B8 68% · #8CE0DC 58% · #C6EFA0 40% · #A6D8FF 35% | #0D9A68 25% · #0A8C96 22% · #4C8F2C 11% · #0B5F8A 15% |
| Primary accent | #0A5C3E | #83EFBD |
| Secondary accent | #095C5A | #75EDE9 |
| Text, second text | #121E18 · #48554E | #EFF9F4 · #CEDED5 |
| Solid surface | #ECFCF3 · #FFFFFF | #0D1812 · #16221C |
| Card glass: sheen, body, end | #FFFFFF 82% · #F3FCF7 60% · #F3FCF7 42% | #ACE3CA 16% · #96CCB4 11% · #86BCA4 8% |
| Floating glass | #FFFFFF 97% · #F3FCF7 91% · #F3FCF7 87% | #2D453A 96% · #20372D 91% · #132A21 91% |
| Blurred glass | #FFFFFF 76% · #F3FCF7 62% · #F3FCF7 50% | #385046 64% · #22392F 63% · #11281F 57% |
| Sheet | #F3FCF7 71% | #11281F 74% |
| Border: lit, middle, shade | #FFFFFF · #FFFFFF 55% · #70A08B 24% | #C2FAE1 44% · #B2E9D0 13% · #9CD2BA 9% |
| Shadow | #214F3D 11% · #1C4A38 20% | #000000 22% · #000000 42% |
| Chosen: fill, text | #1C9669 17% · #085137 | #38A87B 28% · #CCF4DF |
| Main button, its text | #15806D · #0A6646 · #FFFFFF | #68EACD · #5DCA9A · #002B19 |
| Hero card | #0E8159 · #086C6A | #09714E · #005251 |
| Create, edit, manage | #479B76 · #C7792E · #36999B | #479B76 · #C7792E · #36999B |
| Security, enhance, advanced | #5789EA · #857CF3 · #DC6388 | #5789EA · #857CF3 · #DC6388 |

### Arctic Ice

| Token | Light | Dark |
|---|---|---|
| Background, top to bottom | #FBFEFF · #F1F9FD · #E4F1F8 | #10222F · #0D1B27 · #09131C |
| Gradient lights | #B4E2FA 78% · #D0DAEA 70% · #BFEFF2 60% · #D3D8FB 42% | #3B8DB8 27% · #7D9DB5 19% · #3FA9B8 18% · #5068A8 18% |
| Primary accent | #03598B | #B8DFFF |
| Secondary accent | #005D74 | #99E5FF |
| Text, second text | #131D24 · #4B565F | #F0F7FE · #CFDCE6 |
| Solid surface | #F2F9FF · #FFFFFF | #0D161E · #172128 |
| Card glass: sheen, body, end | #FFFFFF 78% · #F7FAFC 53% · #F7FAFC 36% | #C7DAE3 15% · #B2C4CD 10% · #A1B3BC 7% |
| Floating glass | #FFFFFF 97% · #F7FAFC 89% · #F7FAFC 85% | #374247 96% · #2A3439 90% · #1D272C 89% |
| Blurred glass | #FFFFFF 73% · #F7FAFC 58% · #F7FAFC 45% | #424D52 60% · #2C363B 59% · #1B252A 53% |
| Sheet | #F7FAFC 66% | #1B252A 70% |
| Border: lit, middle, shade | #FFFFFF · #FFFFFF 55% · #8799A1 24% | #DEF1FA 44% · #CDE0E9 13% · #B7C9D2 9% |
| Shadow | #394950 11% · #35444C 20% | #000000 22% · #000000 42% |
| Chosen: fill, text | #3A8AC3 17% · #004A77 | #4E9CD7 28% · #DAEEFE |
| Main button, its text | #027BA2 · #0D5E90 · #FFFFFF | #98DEFF · #6FBDFA · #002643 |
| Hero card | #2376AE · #136981 | #0D689F · #075063 |
| Create, edit, manage | #5791BE · #CD744C · #4097A8 | #5791BE · #CD744C · #4097A8 |
| Security, enhance, advanced | #459B76 · #857DEE · #D068A3 | #459B76 · #857DEE · #D068A3 |

### Cosmic Indigo

| Token | Light | Dark |
|---|---|---|
| Background, top to bottom | #F8F8FF · #EFEFFE · #E3E4FB | #0E0E34 · #0A0B29 · #06071A |
| Gradient lights | #A3A8FF 70% · #C3A6FF 58% · #93C0FF 50% · #E4B8F5 35% | #3A3FE0 58% · #7A3FE0 42% · #1B57C0 40% · #A03FB8 22% |
| Primary accent | #3327BC | #CCD6FE |
| Secondary accent | #541FAB | #D9D2FF |
| Text, second text | #191B25 · #414450 | #F1F3FC · #D3D7E5 |
| Solid surface | #F6F8FF · #FFFFFF | #13151F · #1D1F29 |
| Card glass: sheen, body, end | #FFFFFF 82% · #F9F9FF 60% · #F9F9FF 42% | #D2D4FE 16% · #BBBDF2 11% · #ABACE1 8% |
| Floating glass | #FFFFFF 97% · #F9F9FF 91% · #F9F9FF 87% | #3D3E53 96% · #303145 91% · #242437 91% |
| Blurred glass | #FFFFFF 76% · #F9F9FF 62% · #F9F9FF 50% | #494A5F 64% · #323347 63% · #222235 57% |
| Sheet | #F9F9FF 71% | #222235 74% |
| Border: lit, middle, shade | #FFFFFF · #FFFFFF 55% · #9193BB 24% | #EBEDFE 44% · #D8DAFE 13% · #C0C2F8 9% |
| Shadow | #434367 11% · #3F3F62 20% | #000000 22% · #000000 42% |
| Chosen: fill, text | #6876FE 17% · #2F27AD | #7D8EF8 28% · #E5EAFF |
| Main button, its text | #7A55EE · #4343D6 · #FFFFFF | #D3D0FD · #A3B2FC · #191D55 |
| Hero card | #565EF2 · #713ED6 | #4B4FE2 · #5B1DBA |
| Create, edit, manage | #7181F9 · #DD6A32 · #0099B0 | #7181F9 · #DD6A32 · #0099B0 |
| Security, enhance, advanced | #159F70 · #A96BFC · #E158A9 | #159F70 · #A96BFC · #E158A9 |

### Graphite Luxe

| Token | Light | Dark |
|---|---|---|
| Background, top to bottom | #FAFAFB · #F1F2F4 · #E5E7EB | #1E2024 · #17191C · #101113 |
| Gradient lights | #CDD3DC 80% · #E3DFDA 70% · #C0C8D3 52% · #DAD6DE 40% | #525963 44% · #5B554F 26% · #3C4452 39% · #45424C 26% |
| Primary accent | #47515F | #CFDBEC |
| Secondary accent | #48515E | #D0DBEA |
| Text, second text | #161C25 · #49515B | #EFF4FC · #D2DBE7 |
| Solid surface | #F4F8FF · #FFFFFF | #10161F · #192029 |
| Card glass: sheen, body, end | #FFFFFF 82% · #F9FAFB 60% · #F9FAFB 42% | #D3D7DD 16% · #BDC1C7 11% · #ADB1B7 8% |
| Floating glass | #FFFFFF 97% · #F9FAFB 91% · #F9FAFB 87% | #3E4043 96% · #313336 91% · #242629 91% |
| Blurred glass | #FFFFFF 76% · #F9FAFB 62% · #F9FAFB 50% | #494B4F 64% · #333538 63% · #222427 57% |
| Sheet | #F9FAFB 71% | #222427 74% |
| Border: lit, middle, shade | #FFFFFF · #FFFFFF 55% · #92969C 24% | #EAEEF4 44% · #D9DDE3 13% · #C3C7CD 9% |
| Shadow | #44474C 11% · #3F4247 20% | #000000 22% · #000000 42% |
| Chosen: fill, text | #7A8594 17% · #3E4755 | #8C97A6 28% · #E0ECFD |
| Main button, its text | #687382 · #505A68 · #FFFFFF | #CAD5E6 · #ACB7C7 · #1C2430 |
| Hero card | #677280 · #576270 | #5A6472 · #404A57 |
| Create, edit, manage | #6F8CC0 · #B18164 · #669398 | #6F8CC0 · #B18164 · #669398 |
| Security, enhance, advanced | #6D947A · #8F83C3 · #B97991 | #6D947A · #8F83C3 · #B97991 |

### Custom

| Token | Light | Dark |
|---|---|---|
| Background, top to bottom | #FBFAFF · #F4F2FF · #EBE7FD | #1F1636 · #1A1130 · #130928 |
| Gradient lights | #CBBEFC 68% · #A6C8FC 58% · #9FCAFD 44% · #C1C1FE 34% | #6E50B9 42% · #3463A9 35% · #0063BB 26% · #634CD4 20% |
| Primary accent | #5324CD | #D6D7FD |
| Secondary accent | #004E95 | #C0DDFF |
| Text, second text | #1B1B25 · #4C4D59 | #F3F3FC · #D8D9E8 |
| Solid surface | #F7F7FF · #FFFFFF | #15151F · #1F1F29 |
| Card glass: sheen, body, end | #FFFFFF 82% · #FAF9FF 60% · #FAF9FF 42% | #D9D2FD 16% · #C4BAF0 11% · #B3AADE 8% |
| Floating glass | #FFFFFF 97% · #FAF9FF 91% · #FAF9FF 87% | #413D52 96% · #343044 91% · #272336 91% |
| Blurred glass | #FFFFFF 76% · #FAF9FF 62% · #FAF9FF 50% | #4C495E 64% · #363246 63% · #252134 57% |
| Sheet | #FAF9FF 71% | #252134 74% |
| Border: lit, middle, shade | #FFFFFF · #FFFFFF 55% · #9891BA 24% | #EFECFF 44% · #DED9FD 13% · #C9C0F5 9% |
| Shadow | #494266 11% · #453D61 20% | #000000 22% · #000000 42% |
| Chosen: fill, text | #8070F9 17% · #4A29B2 | #9187FD 28% · #E9E9FE |
| Main button, its text | #495FFD · #5D36DC · #FFFFFF | #C5D4FE · #B0AFFB · #231A54 |
| Hero card | #7153F8 · #0361B5 | #6542E7 · #00498D |
| Create, edit, manage | #877BF6 · #DD6A32 · #0099B0 | #877BF6 · #DD6A32 · #0099B0 |
| Security, enhance, advanced | #159F70 · #3C89FE · #E158A9 | #159F70 · #3C89FE · #E158A9 |

## Type

Manrope (SIL Open Font License), one variable file. All sizes follow the font size of the phone.

| Use | Size / line | Weight |
|---|---|---|
| Display | 34 / 42 | 800 |
| Greeting, titles of main screens | 26–30 / 33–38 | 800 |
| Screen title | 20–22 / 27–29 | 700 |
| Section, card title | 14–16 / 20–23 | 700 |
| Body | 14–16 / 21–24 | 500 |
| Description | 12 / 17 | 500 |
| Button | 14 / 20 | 700 |
| Caption | 11–12 / 15–16 | 600 |

Captions on buttons, tabs and tool bars shrink a little before they would be cut off. File names use up to two or three lines and end with “…”.

## Space

4, 8, 12, 16, 24, 32 dp. Touch target 48 dp. Forms up to 640 dp, content up to 1200 dp wide.

## Shape

| Token | Corner | Use |
|---|---|---|
| `GlassShape.chip` | 14 dp | Chips, fields |
| `GlassShape.card` | 22 dp | Cards |
| `GlassShape.panel` | 28 dp | Floating panels, tool bars of editors |
| `GlassShape.capsule` | round ends | Buttons, search, navigation, page counter |
| `GlassShape.circle` | circle | Back, settings |
