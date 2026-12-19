package com.source.hub;

import org.junit.Test;
import java.util.Arrays;
import java.util.Locale;
import static org.junit.Assert.*;

public class VoiceAndDialogueTest {

    @Test
    public void energyVadDetectsSpeechSoftPauseEndOfTurnAndBargeIn() {
        EnergyVad vad = new EnergyVad();
        short[] loud = new short[1600];
        short[] quiet = new short[1600];
        Arrays.fill(loud, (short) 4000);
        assertTrue(vad.isBargeIn(loud, loud.length));
        assertEquals(EnergyVad.TurnState.SPEAKING, vad.feed(loud, loud.length, 1000L));
        assertEquals(EnergyVad.TurnState.SOFT_PAUSE, vad.feed(quiet, quiet.length, 1800L));
        assertEquals(EnergyVad.TurnState.END_OF_TURN, vad.feed(quiet, quiet.length, 2300L));
    }

    @Test
    public void voiceProsodyCoversSixVoicesElevenModesAndLanguageSwitching() {
        assertEquals(6, VoiceProsody.CORE_VOICES.size());
        assertEquals(11, VoiceProsody.MODES.size());
        float[] pr = VoiceProsody.modulateProsody(VoiceProsody.findVoice("Eve"), "Meditation", "Breathe gently.");
        assertTrue(pr[1] < 1.0f);
        assertEquals("es", VoiceProsody.detectLanguage("Hola, gracias por favor").getLanguage());
        assertEquals("fr", VoiceProsody.detectLanguage("Bonjour merci").getLanguage());
        assertEquals(Locale.US, VoiceProsody.detectLanguage("Run the build now"));
    }

    @Test
    public void dialogueTreeNegotiatesAlternativeSlotsCapturesAllergyAndEscalates() {
        DialogueTreeEngine d = new DialogueTreeEngine("7:00 PM", Arrays.asList("7:30 PM", "8:00 PM"));
        DialogueTreeEngine.StepOutcome s1 = d.processCounterpartyTurn("Sorry, 7:00 PM is full.");
        assertEquals("NEGOTIATING_SLOT", s1.state);
        assertTrue(s1.nextReply.contains("7:30 PM"));

        DialogueTreeEngine.StepOutcome s2 = d.processCounterpartyTurn("We have a peanut allergy note for a window booth.");
        assertTrue(s2.capturedData.optJSONArray("allergies").length() == 1);
        assertTrue(s2.capturedData.optJSONArray("specialRequests").length() == 1);

        DialogueTreeEngine.StepOutcome s3 = d.processCounterpartyTurn("We need your credit card deposit to hold.");
        assertTrue(s3.escalateToHuman);
        assertEquals("ESCALATE_HUMAN", s3.state);
    }
}
