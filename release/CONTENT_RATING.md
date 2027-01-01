# Content rating and ads declaration

## Questionnaire (IARC)

Email address: the owner's. Category: **All other app types** (a utility, not a game and not a social app).

| Topic | Answer |
| --- | --- |
| Violence, blood, frightening content | No |
| Sexual content or nudity | No |
| Offensive language | No |
| Drugs, alcohol, tobacco | No |
| Gambling, real or simulated, or cash rewards | No |
| Users can interact or exchange content with each other | No. The share button opens Android's share sheet with a short text; there is no communication inside the app |
| The app shares the user's current physical location with other users | No |
| The app lets users buy digital goods | No |
| The app is a web browser or search engine | No |
| News or educational product | No |

Expected result: Everyone (ESRB), PEGI 3, USK 0. Play shows the final result after you send the form. The wording of the questions can change, so read each one.

## Contains ads

Choose **Yes, my app contains ads**. The app shows AdMob banners, one native ad in the lesson list, interstitials after a saved lug round, app open ads and an optional rewarded ad.

The app asks AdMob only for ads rated G (`MAX_AD_CONTENT_RATING_G` in `GoogleAdsManager.kt`), because Play expects ads to fit the content rating of the app. Use the same limit in the AdMob account under Blocking controls.

## Target audience

`MASTER_PROMPT.md` asks for adults and a general audience, not directed at children. Choose 13 to 15, 16 to 17, and 18 and over, and answer No to "Could your store listing unintentionally appeal to children?". Choosing only 18 and over is also possible and even simpler. The app then does not fall under the Families policy. Do not add a younger age group: consent and ad settings are not made for children.
