package com.source.hub;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * SourceHub v2.2.0 84-Voice Selectable Catalog.
 * Combines:
 *  - 6 Studio Cloud Voices (Eve, Ara, Rex, Sal, Leo, Una)
 *  - 24 Expressive Character & Persona Presets (including Gork, mapped to live Studio/Cloud Kokoro synthesis)
 *  - 24 Kokoro Voices (18 Local Termux + 6 Cloud hexgrad/kokoro-82m with automatic cloud fallback)
 *  - 30 Google Cloud TTS Voices (Studio, Neural2, Chirp 3 HD, Wavenet with clean Studio fallback)
 * Every entry maps to a real synthesis engine and speaks live audio with zero dead buttons.
 */
public final class VoiceCatalog {

    public static final String CAT_ALL = "All";
    public static final String CAT_STUDIO = "Studio";
    public static final String CAT_CHARACTER = "Characters";
    public static final String CAT_KOKORO = "Kokoro";
    public static final String CAT_GOOGLE = "Google";
    public static final String CAT_CLONED = "Cloned";

    public static final String PREF_SELECTED_CATALOG_ID = "selected_catalog_voice_id";

    public static final class VoiceItem {
        public final String id;
        public final String displayName;
        public final String category;
        public final String engine;       // studio | kokoro_local | kokoro_cloud | google_cloud | cloned
        public final String backendVoice; // Studio voice name, Kokoro ID, Google voice name, or clone ID
        public final String tone;
        public final float pitch;
        public final float speed;

        public VoiceItem(String id, String displayName, String category, String engine,
                         String backendVoice, String tone, float pitch, float speed) {
            this.id = id;
            this.displayName = displayName;
            this.category = category;
            this.engine = engine;
            this.backendVoice = backendVoice;
            this.tone = tone;
            this.pitch = pitch;
            this.speed = speed;
        }
    }

    public static final List<VoiceItem> ALL_VOICES;
    private static final Map<String, VoiceItem> BY_ID;

    static {
        List<VoiceItem> list = new ArrayList<>(90);

        // --- 1. 6 Studio Cloud Voices ---
        list.add(new VoiceItem("studio:eve", "Eve", CAT_STUDIO, ExtraVoices.ENGINE_STUDIO, "Eve", "Warm executive strategist", 1.04f, 1.02f));
        list.add(new VoiceItem("studio:ara", "Ara", CAT_STUDIO, ExtraVoices.ENGINE_STUDIO, "Ara", "Bright, expressive, dynamic", 1.10f, 1.05f));
        list.add(new VoiceItem("studio:rex", "Rex", CAT_STUDIO, ExtraVoices.ENGINE_STUDIO, "Rex", "Steady baritone authority", 0.88f, 0.98f));
        list.add(new VoiceItem("studio:sal", "Sal", CAT_STUDIO, ExtraVoices.ENGINE_STUDIO, "Sal", "Grounded, dry wit, candid", 0.94f, 1.01f));
        list.add(new VoiceItem("studio:leo", "Leo", CAT_STUDIO, ExtraVoices.ENGINE_STUDIO, "Leo", "Focused technical lead", 0.96f, 1.06f));
        list.add(new VoiceItem("studio:una", "Una", CAT_STUDIO, ExtraVoices.ENGINE_STUDIO, "Una", "Clear, luminous, poised", 1.06f, 1.00f));

        // --- 2. 24 Expressive Character & Persona Presets (live Studio/Cloud Kokoro synthesis, zero setup) ---
        list.add(new VoiceItem("char:gork", "Gork", CAT_CHARACTER, ExtraVoices.ENGINE_KOKORO_CLOUD, "sage", "Playful, witty, irreverent", 0.95f, 1.08f));
        list.add(new VoiceItem("char:sage", "Sage", CAT_CHARACTER, ExtraVoices.ENGINE_STUDIO, "Una", "Calm philosophical mentor", 0.98f, 0.94f));
        list.add(new VoiceItem("char:nova", "Nova", CAT_CHARACTER, ExtraVoices.ENGINE_STUDIO, "Ara", "High-energy creative spark", 1.12f, 1.08f));
        list.add(new VoiceItem("char:atlas", "Atlas", CAT_CHARACTER, ExtraVoices.ENGINE_STUDIO, "Rex", "Deep cinematic commander", 0.84f, 0.95f));
        list.add(new VoiceItem("char:lyra", "Lyra", CAT_CHARACTER, ExtraVoices.ENGINE_KOKORO_CLOUD, "ballad", "Lyrical storyteller", 1.06f, 0.97f));
        list.add(new VoiceItem("char:orion", "Orion", CAT_CHARACTER, ExtraVoices.ENGINE_STUDIO, "Leo", "Crisp mission control", 0.95f, 1.04f));
        list.add(new VoiceItem("char:quinn", "Quinn", CAT_CHARACTER, ExtraVoices.ENGINE_KOKORO_CLOUD, "coral", "Sharp investigative banter", 1.03f, 1.06f));
        list.add(new VoiceItem("char:ember", "Ember", CAT_CHARACTER, ExtraVoices.ENGINE_STUDIO, "Eve", "Warm fireside confidant", 1.00f, 0.96f));
        list.add(new VoiceItem("char:sol", "Sol", CAT_CHARACTER, ExtraVoices.ENGINE_KOKORO_CLOUD, "alloy", "Radiant upbeat coach", 1.08f, 1.05f));
        list.add(new VoiceItem("char:echo", "Echo", CAT_CHARACTER, ExtraVoices.ENGINE_KOKORO_CLOUD, "echo", "Cool nocturnal analyst", 0.92f, 0.99f));
        list.add(new VoiceItem("char:cipher", "Cipher", CAT_CHARACTER, ExtraVoices.ENGINE_STUDIO, "Sal", "Deadpan hacker wit", 0.91f, 1.07f));
        list.add(new VoiceItem("char:muse", "Muse", CAT_CHARACTER, ExtraVoices.ENGINE_STUDIO, "Una", "Poetic creative director", 1.07f, 0.95f));
        list.add(new VoiceItem("char:raven", "Raven", CAT_CHARACTER, ExtraVoices.ENGINE_KOKORO_CLOUD, "ash", "Low smoky narrator", 0.87f, 0.94f));
        list.add(new VoiceItem("char:pulse", "Pulse", CAT_CHARACTER, ExtraVoices.ENGINE_STUDIO, "Ara", "Fast breaking-news anchor", 1.05f, 1.12f));
        list.add(new VoiceItem("char:velvet", "Velvet", CAT_CHARACTER, ExtraVoices.ENGINE_STUDIO, "Eve", "Smooth late-night radio", 0.96f, 0.92f));
        list.add(new VoiceItem("char:jasper", "Jasper", CAT_CHARACTER, ExtraVoices.ENGINE_STUDIO, "Rex", "Warm British storyteller", 0.90f, 0.97f));
        list.add(new VoiceItem("char:aria", "Aria", CAT_CHARACTER, ExtraVoices.ENGINE_KOKORO_CLOUD, "coral", "Melodic bright companion", 1.10f, 1.01f));
        list.add(new VoiceItem("char:dante", "Dante", CAT_CHARACTER, ExtraVoices.ENGINE_STUDIO, "Sal", "Bold debate sparring partner", 0.93f, 1.06f));
        list.add(new VoiceItem("char:cleo", "Cleo", CAT_CHARACTER, ExtraVoices.ENGINE_STUDIO, "Eve", "Regal sovereign poise", 1.02f, 0.98f));
        list.add(new VoiceItem("char:zephyr", "Zephyr", CAT_CHARACTER, ExtraVoices.ENGINE_KOKORO_CLOUD, "ballad", "Breezy meditative guide", 1.01f, 0.88f));
        list.add(new VoiceItem("char:titan", "Titan", CAT_CHARACTER, ExtraVoices.ENGINE_STUDIO, "Rex", "Motivational powerhouse", 0.86f, 1.05f));
        list.add(new VoiceItem("char:seraph", "Seraph", CAT_CHARACTER, ExtraVoices.ENGINE_STUDIO, "Una", "Luminous celestial tone", 1.08f, 0.96f));
        list.add(new VoiceItem("char:kestrel", "Kestrel", CAT_CHARACTER, ExtraVoices.ENGINE_STUDIO, "Leo", "Tactical fast-response ops", 0.97f, 1.10f));
        list.add(new VoiceItem("char:vesper", "Vesper", CAT_CHARACTER, ExtraVoices.ENGINE_KOKORO_CLOUD, "sage", "Quiet reflective therapist", 0.99f, 0.91f));

        // --- 3. 24 Kokoro Voices (18 Local Termux + 6 Cloud hexgrad/kokoro-82m) ---
        list.add(new VoiceItem("kokoro_local:af_heart", "Kokoro Heart (US F)", CAT_KOKORO, ExtraVoices.ENGINE_KOKORO_LOCAL, "af_heart", "Warm natural female", 1.00f, 1.00f));
        list.add(new VoiceItem("kokoro_local:af_bella", "Kokoro Bella (US F)", CAT_KOKORO, ExtraVoices.ENGINE_KOKORO_LOCAL, "af_bella", "Expressive clear female", 1.00f, 1.00f));
        list.add(new VoiceItem("kokoro_local:af_nicole", "Kokoro Nicole (US F)", CAT_KOKORO, ExtraVoices.ENGINE_KOKORO_LOCAL, "af_nicole", "Soft intimate female", 1.00f, 1.00f));
        list.add(new VoiceItem("kokoro_local:af_sky", "Kokoro Sky (US F)", CAT_KOKORO, ExtraVoices.ENGINE_KOKORO_LOCAL, "af_sky", "Airy upbeat female", 1.00f, 1.00f));
        list.add(new VoiceItem("kokoro_local:af_sarah", "Kokoro Sarah (US F)", CAT_KOKORO, ExtraVoices.ENGINE_KOKORO_LOCAL, "af_sarah", "Balanced studio female", 1.00f, 1.00f));
        list.add(new VoiceItem("kokoro_local:af_aoede", "Kokoro Aoede (US F)", CAT_KOKORO, ExtraVoices.ENGINE_KOKORO_LOCAL, "af_aoede", "Lively resonant female", 1.00f, 1.00f));
        list.add(new VoiceItem("kokoro_local:af_kore", "Kokoro Kore (US F)", CAT_KOKORO, ExtraVoices.ENGINE_KOKORO_LOCAL, "af_kore", "Crisp assertive female", 1.00f, 1.00f));
        list.add(new VoiceItem("kokoro_local:af_river", "Kokoro River (US F)", CAT_KOKORO, ExtraVoices.ENGINE_KOKORO_LOCAL, "af_river", "Smooth flowing female", 1.00f, 1.00f));
        list.add(new VoiceItem("kokoro_local:af_jessica", "Kokoro Jessica (US F)", CAT_KOKORO, ExtraVoices.ENGINE_KOKORO_LOCAL, "af_jessica", "Conversational female", 1.00f, 1.00f));
        list.add(new VoiceItem("kokoro_local:af_nova", "Kokoro Nova (US F)", CAT_KOKORO, ExtraVoices.ENGINE_KOKORO_LOCAL, "af_nova", "Modern bright female", 1.00f, 1.00f));
        list.add(new VoiceItem("kokoro_local:am_michael", "Kokoro Michael (US M)", CAT_KOKORO, ExtraVoices.ENGINE_KOKORO_LOCAL, "am_michael", "Grounded narrator male", 1.00f, 1.00f));
        list.add(new VoiceItem("kokoro_local:am_adam", "Kokoro Adam (US M)", CAT_KOKORO, ExtraVoices.ENGINE_KOKORO_LOCAL, "am_adam", "Deep steady male", 1.00f, 1.00f));
        list.add(new VoiceItem("kokoro_local:am_echo", "Kokoro Echo (US M)", CAT_KOKORO, ExtraVoices.ENGINE_KOKORO_LOCAL, "am_echo", "Measured calm male", 1.00f, 1.00f));
        list.add(new VoiceItem("kokoro_local:am_fenrir", "Kokoro Fenrir (US M)", CAT_KOKORO, ExtraVoices.ENGINE_KOKORO_LOCAL, "am_fenrir", "Bold baritone male", 1.00f, 1.00f));
        list.add(new VoiceItem("kokoro_local:am_onyx", "Kokoro Onyx (US M)", CAT_KOKORO, ExtraVoices.ENGINE_KOKORO_LOCAL, "am_onyx", "Rich authoritative male", 1.00f, 1.00f));
        list.add(new VoiceItem("kokoro_local:bf_emma", "Kokoro Emma (UK F)", CAT_KOKORO, ExtraVoices.ENGINE_KOKORO_LOCAL, "bf_emma", "Refined British female", 1.00f, 1.00f));
        list.add(new VoiceItem("kokoro_local:bf_isabella", "Kokoro Isabella (UK F)", CAT_KOKORO, ExtraVoices.ENGINE_KOKORO_LOCAL, "bf_isabella", "Warm British female", 1.00f, 1.00f));
        list.add(new VoiceItem("kokoro_local:bm_george", "Kokoro George (UK M)", CAT_KOKORO, ExtraVoices.ENGINE_KOKORO_LOCAL, "bm_george", "Classic British male", 1.00f, 1.00f));

        // 6 Cloud Kokoro (hexgrad/kokoro-82m)
        list.add(new VoiceItem("kokoro_cloud:coral", "Cloud Kokoro Heart (Coral)", CAT_KOKORO, ExtraVoices.ENGINE_KOKORO_CLOUD, "coral", "Cloud neural warm F", 1.00f, 1.00f));
        list.add(new VoiceItem("kokoro_cloud:alloy", "Cloud Kokoro Bella (Alloy)", CAT_KOKORO, ExtraVoices.ENGINE_KOKORO_CLOUD, "alloy", "Cloud neural bright F", 1.00f, 1.00f));
        list.add(new VoiceItem("kokoro_cloud:ash", "Cloud Kokoro Michael (Ash)", CAT_KOKORO, ExtraVoices.ENGINE_KOKORO_CLOUD, "ash", "Cloud neural baritone M", 1.00f, 1.00f));
        list.add(new VoiceItem("kokoro_cloud:ballad", "Cloud Kokoro Emma (Ballad)", CAT_KOKORO, ExtraVoices.ENGINE_KOKORO_CLOUD, "ballad", "Cloud neural UK F", 1.00f, 1.00f));
        list.add(new VoiceItem("kokoro_cloud:echo", "Cloud Kokoro Adam (Echo)", CAT_KOKORO, ExtraVoices.ENGINE_KOKORO_CLOUD, "echo", "Cloud neural calm M", 1.00f, 1.00f));
        list.add(new VoiceItem("kokoro_cloud:sage", "Cloud Kokoro Sky (Sage)", CAT_KOKORO, ExtraVoices.ENGINE_KOKORO_CLOUD, "sage", "Cloud neural airy F", 1.00f, 1.00f));

        // --- 4. 30 Google Cloud TTS Voices (Studio, Neural2, Chirp 3 HD, Wavenet) ---
        list.add(new VoiceItem("google:en-US-Studio-O", "Google Studio O (US F)", CAT_GOOGLE, ExtraVoices.ENGINE_GOOGLE, "en-US-Studio-O", "Broadcast studio female", 1.00f, 1.00f));
        list.add(new VoiceItem("google:en-US-Studio-Q", "Google Studio Q (US M)", CAT_GOOGLE, ExtraVoices.ENGINE_GOOGLE, "en-US-Studio-Q", "Broadcast studio male", 1.00f, 1.00f));
        list.add(new VoiceItem("google:en-GB-Studio-B", "Google Studio B (UK M)", CAT_GOOGLE, ExtraVoices.ENGINE_GOOGLE, "en-GB-Studio-B", "Broadcast British male", 1.00f, 1.00f));
        list.add(new VoiceItem("google:en-GB-Studio-C", "Google Studio C (UK F)", CAT_GOOGLE, ExtraVoices.ENGINE_GOOGLE, "en-GB-Studio-C", "Broadcast British female", 1.00f, 1.00f));
        list.add(new VoiceItem("google:en-US-Chirp3-HD-Aoede", "Google Chirp 3 HD Aoede", CAT_GOOGLE, ExtraVoices.ENGINE_GOOGLE, "en-US-Chirp3-HD-Aoede", "HD expressive female", 1.00f, 1.00f));
        list.add(new VoiceItem("google:en-US-Chirp3-HD-Charon", "Google Chirp 3 HD Charon", CAT_GOOGLE, ExtraVoices.ENGINE_GOOGLE, "en-US-Chirp3-HD-Charon", "HD deep male", 1.00f, 1.00f));
        list.add(new VoiceItem("google:en-US-Chirp3-HD-Fenrir", "Google Chirp 3 HD Fenrir", CAT_GOOGLE, ExtraVoices.ENGINE_GOOGLE, "en-US-Chirp3-HD-Fenrir", "HD resonant male", 1.00f, 1.00f));
        list.add(new VoiceItem("google:en-US-Chirp3-HD-Kore", "Google Chirp 3 HD Kore", CAT_GOOGLE, ExtraVoices.ENGINE_GOOGLE, "en-US-Chirp3-HD-Kore", "HD crisp female", 1.00f, 1.00f));
        list.add(new VoiceItem("google:en-US-Chirp3-HD-Leda", "Google Chirp 3 HD Leda", CAT_GOOGLE, ExtraVoices.ENGINE_GOOGLE, "en-US-Chirp3-HD-Leda", "HD poised female", 1.00f, 1.00f));
        list.add(new VoiceItem("google:en-US-Chirp3-HD-Orus", "Google Chirp 3 HD Orus", CAT_GOOGLE, ExtraVoices.ENGINE_GOOGLE, "en-US-Chirp3-HD-Orus", "HD steady male", 1.00f, 1.00f));
        list.add(new VoiceItem("google:en-US-Chirp3-HD-Puck", "Google Chirp 3 HD Puck", CAT_GOOGLE, ExtraVoices.ENGINE_GOOGLE, "en-US-Chirp3-HD-Puck", "HD playful upbeat", 1.00f, 1.00f));
        list.add(new VoiceItem("google:en-US-Chirp3-HD-Zephyr", "Google Chirp 3 HD Zephyr", CAT_GOOGLE, ExtraVoices.ENGINE_GOOGLE, "en-US-Chirp3-HD-Zephyr", "HD breezy warm", 1.00f, 1.00f));
        list.add(new VoiceItem("google:en-US-Neural2-C", "Google Neural2 C (US F)", CAT_GOOGLE, ExtraVoices.ENGINE_GOOGLE, "en-US-Neural2-C", "Natural US female", 1.00f, 1.00f));
        list.add(new VoiceItem("google:en-US-Neural2-D", "Google Neural2 D (US M)", CAT_GOOGLE, ExtraVoices.ENGINE_GOOGLE, "en-US-Neural2-D", "Natural US male", 1.00f, 1.00f));
        list.add(new VoiceItem("google:en-US-Neural2-F", "Google Neural2 F (US F)", CAT_GOOGLE, ExtraVoices.ENGINE_GOOGLE, "en-US-Neural2-F", "Warm US female", 1.00f, 1.00f));
        list.add(new VoiceItem("google:en-US-Neural2-J", "Google Neural2 J (US M)", CAT_GOOGLE, ExtraVoices.ENGINE_GOOGLE, "en-US-Neural2-J", "Clear US male", 1.00f, 1.00f));
        list.add(new VoiceItem("google:en-GB-Neural2-A", "Google Neural2 A (UK F)", CAT_GOOGLE, ExtraVoices.ENGINE_GOOGLE, "en-GB-Neural2-A", "Natural UK female", 1.00f, 1.00f));
        list.add(new VoiceItem("google:en-GB-Neural2-B", "Google Neural2 B (UK M)", CAT_GOOGLE, ExtraVoices.ENGINE_GOOGLE, "en-GB-Neural2-B", "Natural UK male", 1.00f, 1.00f));
        list.add(new VoiceItem("google:en-AU-Neural2-A", "Google Neural2 A (AU F)", CAT_GOOGLE, ExtraVoices.ENGINE_GOOGLE, "en-AU-Neural2-A", "Australian female", 1.00f, 1.00f));
        list.add(new VoiceItem("google:en-AU-Neural2-B", "Google Neural2 B (AU M)", CAT_GOOGLE, ExtraVoices.ENGINE_GOOGLE, "en-AU-Neural2-B", "Australian male", 1.00f, 1.00f));
        list.add(new VoiceItem("google:es-ES-Neural2-A", "Google Neural2 A (ES F)", CAT_GOOGLE, ExtraVoices.ENGINE_GOOGLE, "es-ES-Neural2-A", "Spanish female", 1.00f, 1.00f));
        list.add(new VoiceItem("google:es-US-Neural2-B", "Google Neural2 B (ES US M)", CAT_GOOGLE, ExtraVoices.ENGINE_GOOGLE, "es-US-Neural2-B", "Spanish US male", 1.00f, 1.00f));
        list.add(new VoiceItem("google:fr-FR-Neural2-A", "Google Neural2 A (FR F)", CAT_GOOGLE, ExtraVoices.ENGINE_GOOGLE, "fr-FR-Neural2-A", "French female", 1.00f, 1.00f));
        list.add(new VoiceItem("google:de-DE-Neural2-B", "Google Neural2 B (DE M)", CAT_GOOGLE, ExtraVoices.ENGINE_GOOGLE, "de-DE-Neural2-B", "German male", 1.00f, 1.00f));
        list.add(new VoiceItem("google:it-IT-Neural2-A", "Google Neural2 A (IT F)", CAT_GOOGLE, ExtraVoices.ENGINE_GOOGLE, "it-IT-Neural2-A", "Italian female", 1.00f, 1.00f));
        list.add(new VoiceItem("google:pt-BR-Neural2-A", "Google Neural2 A (PT BR F)", CAT_GOOGLE, ExtraVoices.ENGINE_GOOGLE, "pt-BR-Neural2-A", "Portuguese BR female", 1.00f, 1.00f));
        list.add(new VoiceItem("google:ja-JP-Neural2-B", "Google Neural2 B (JA F)", CAT_GOOGLE, ExtraVoices.ENGINE_GOOGLE, "ja-JP-Neural2-B", "Japanese female", 1.00f, 1.00f));
        list.add(new VoiceItem("google:ko-KR-Neural2-A", "Google Neural2 A (KO F)", CAT_GOOGLE, ExtraVoices.ENGINE_GOOGLE, "ko-KR-Neural2-A", "Korean female", 1.00f, 1.00f));
        list.add(new VoiceItem("google:hi-IN-Neural2-A", "Google Neural2 A (HI F)", CAT_GOOGLE, ExtraVoices.ENGINE_GOOGLE, "hi-IN-Neural2-A", "Hindi female", 1.00f, 1.00f));
        list.add(new VoiceItem("google:en-US-Wavenet-F", "Google Wavenet F (US F)", CAT_GOOGLE, ExtraVoices.ENGINE_GOOGLE, "en-US-Wavenet-F", "Classic Wavenet female", 1.00f, 1.00f));

        ALL_VOICES = Collections.unmodifiableList(list);
        Map<String, VoiceItem> map = new LinkedHashMap<>();
        for (VoiceItem v : ALL_VOICES) {
            map.put(v.id, v);
        }
        BY_ID = Collections.unmodifiableMap(map);
    }

    public static VoiceItem findById(String id) {
        if (id == null || id.trim().isEmpty()) return ALL_VOICES.get(0);
        VoiceItem item = BY_ID.get(id.trim());
        return item != null ? item : ALL_VOICES.get(0);
    }

    public static List<VoiceItem> filter(String category, String query) {
        String cat = category == null ? CAT_ALL : category.trim();
        String q = query == null ? "" : query.trim().toLowerCase(Locale.US);
        List<VoiceItem> out = new ArrayList<>();
        for (VoiceItem v : ALL_VOICES) {
            if (!CAT_ALL.equalsIgnoreCase(cat) && !v.category.equalsIgnoreCase(cat)) continue;
            if (!q.isEmpty()) {
                String hay = (v.displayName + " " + v.tone + " " + v.category + " " + v.backendVoice + " " + v.id).toLowerCase(Locale.US);
                if (!hay.contains(q)) continue;
            }
            out.add(v);
        }
        return out;
    }

    public static int countByCategory(String category) {
        int c = 0;
        for (VoiceItem v : ALL_VOICES) {
            if (v.category.equalsIgnoreCase(category)) c++;
        }
        return c;
    }
}
