# Luna Companion

A female AI companion for Minecraft servers, powered by the Google Gemini API. Luna lives in server chat: whenever she encounters a player, that player can integrate their own Gemini API key with her and become her master, and she answers every chat message in character using that key. Keys are provided voluntarily, stored only on the server, and never shared between players.

## Install

1. Install the Fabric Loader (>= 0.20.1) and Fabric API for Minecraft 26.3.
2. Drop `lunacompanion-1.0.0.jar` into the server's (or client's) `mods/` folder.
3. Start the server. Luna is now listening in chat.
4. Get a Gemini API key at https://aistudio.google.com/apikey.

## Use

1. Join the server. Luna greets you on arrival.
2. Run `/luna key "YOUR_GEMINI_KEY"` to integrate your Gemini API key and become Luna's master.
3. Chat normally in the game chat. Luna replies as `<Luna> ...`, addressing you as "Master <name>".
4. Run `/luna key` (without arguments) to see your masked key.
5. Run `/luna unbind` to break the bond and delete your stored key.

### Behaviour details

- Every chat message from an integrated player is sent to Gemini with Luna's character definition, the player's key and a short conversation context (last few messages).
- Players without a key are greeted as strangers and get an in-character hint about `/luna key`.
- If the API call fails, Luna replies with an in-character error note instead of crashing; API calls run on a background thread so the server never blocks.
- Keys are persisted in `<world>/data/lunacompanion_keys.json`.

### Notes

- Gemini model: `gemini-2.0-flash` via `generativelanguage.googleapis.com/v1beta`.
- Only JDK-based HTTP code; no external HTTP libraries.

---

More Minecraft mod projects by EnderDevelopment: https://github.com/EnderDevelopment

Project page: https://dash.enderdevelopment.com/community/3e3cae96-7d4b-4316-b186-e92d82f1c0dd?utm_source=github&utm_medium=readme&utm_campaign=auto_publish&utm_content=3e3cae96-7d4b-4316-b186-e92d82f1c0dd
