package p2pchat.gui;

import org.junit.jupiter.api.Test;
import p2pchat.network.ConnectionState;
import p2pchat.network.DisconnectReason;

import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.*;

class TextsTest {

    @Test
    void timeIsHoursAndMinutesInTheGivenZone() {
        // 1_700_000_000_000 ms = 2023-11-14 22:13:20 UTC
        assertEquals("22:13", Texts.time(1_700_000_000_000L, ZoneId.of("UTC")));
        assertEquals("23:13", Texts.time(1_700_000_000_000L, ZoneId.of("Europe/Budapest")));
    }

    @Test
    void timeIsZeroPadded() {
        assertEquals("00:00", Texts.time(0L, ZoneId.of("UTC")));
    }

    @Test
    void everyStateHasATitle() {
        for (ConnectionState s : ConnectionState.values()) {
            assertFalse(Texts.stateTitle(s).isBlank(), s.name());
        }
        assertEquals("Connected", Texts.stateTitle(ConnectionState.CONNECTED));
        assertEquals("Not connected", Texts.stateTitle(ConnectionState.DISCONNECTED));
    }

    @Test
    void connectedDetailNamesPeerAndEndpoint() {
        String detail = Texts.statusDetail(ConnectionState.CONNECTED, "bob", "joined 127.0.0.1:5001");
        assertTrue(detail.contains("bob"));
        assertTrue(detail.contains("127.0.0.1:5001"));
    }

    @Test
    void connectedDetailCopesWithMissingPeerAndEndpoint() {
        assertEquals("Peer: \u2026", Texts.statusDetail(ConnectionState.CONNECTED, null, null));
        assertEquals("Peer: bob", Texts.statusDetail(ConnectionState.CONNECTED, "bob", null));
    }

    @Test
    void otherStatesShowTheEndpointOrAHint() {
        assertEquals("hosting on port 5001", Texts.statusDetail(ConnectionState.LISTENING, null, "hosting on port 5001"));
        assertFalse(Texts.statusDetail(ConnectionState.LISTENING, null, null).isBlank());
        assertFalse(Texts.statusDetail(ConnectionState.DISCONNECTED, null, null).isBlank());
        assertFalse(Texts.statusDetail(ConnectionState.CONNECTING, null, null).isBlank());
    }

    @Test
    void disconnectNoticesNameThePeer() {
        assertEquals("You disconnected.", Texts.disconnectNotice(DisconnectReason.LOCAL_CLOSE, "bob"));
        assertEquals("bob left the chat.", Texts.disconnectNotice(DisconnectReason.PEER_LEFT, "bob"));
        assertTrue(Texts.disconnectNotice(DisconnectReason.CONNECTION_LOST, "bob").contains("bob"));
    }

    @Test
    void disconnectNoticesWorkWithoutAPeerName() {
        assertEquals("The other side left the chat.", Texts.disconnectNotice(DisconnectReason.PEER_LEFT, null));
        assertTrue(Texts.disconnectNotice(DisconnectReason.CONNECTION_LOST, null).contains("The other side"));
    }

    @Test
    void onlyALostConnectionIsAProblem() {
        assertTrue(Texts.isProblem(DisconnectReason.CONNECTION_LOST));
        assertFalse(Texts.isProblem(DisconnectReason.PEER_LEFT));
        assertFalse(Texts.isProblem(DisconnectReason.LOCAL_CLOSE));
    }
}
