# Glass Player: Spotify for Meta Quest (APK)

A Spotify player with a liquid-glass look. Once it's packaged as an APK, it plays music
on the Quest itself through Spotify's Web Playback SDK. You need Spotify Premium.

## 1. Create your Spotify app (5 min)
1. Go to https://developer.spotify.com/dashboard and select **Create app**.
2. Under "Which API/SDKs", tick **Web API** and **Web Playback SDK**.
3. Redirect URI: `https://cursedgrove.github.io/glass-player/`, with the trailing slash.
4. Save, then copy the **Client ID**.

## 2. Get the APK (automatic)
Every push to `main` deploys the site to GitHub Pages and builds the APK with GitHub Actions.
Download **GlassPlayer.apk** from the repo's **Releases → latest** page.

## 3. Install on the Quest
1. Turn on Developer Mode for the headset in the Meta Horizon phone app.
2. Plug the Quest into your PC and accept the USB debugging prompt in the headset.
3. Run: `adb install app-release-signed.apk`. SideQuest can install it too.
4. On the Quest, open Library → Unknown Sources → **Glass Player**.

## Using it
- On first launch, paste your Client ID, select Connect Spotify, then select **Start listening**.
- The headset shows up as a Spotify Connect speaker named "Glass Player (Quest)".
- Select the device name above the song title to move playback to your phone or PC.
- Use the ⤡ button for compact widget mode (the small glass player) and ⤢ to go back to the full player.

## Notes
- A URL bar at the top of the app is normal for a sideloaded build. Removing it requires
  a Digital Asset Links file at your domain root, which project pages on GitHub Pages can't host.
- If the app says it can't play audio on the headset, it falls back to remote-control mode
  and controls Spotify on your other devices instead.
- Spotify limits Development Mode apps to 5 users. Add friends under User Management in the dashboard.
