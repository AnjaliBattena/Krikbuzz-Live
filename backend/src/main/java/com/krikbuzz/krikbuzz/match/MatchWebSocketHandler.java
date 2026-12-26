
package com.krikbuzz.krikbuzz.match;

import com.krikbuzz.krikbuzz.chat.ChatMessage;
import tools.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class MatchWebSocketHandler extends TextWebSocketHandler {

    private final BallRepository ballRepository;
    private final ObjectMapper objectMapper;

    private final Map<String, Set<WebSocketSession>> sessions =
            new ConcurrentHashMap<>();

    public MatchWebSocketHandler(
            BallRepository ballRepository,
            ObjectMapper objectMapper) {
        this.ballRepository = ballRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session)
            throws Exception {

        String query = session.getUri().getQuery();

        String matchId = getParameter(query, "matchId");
        String sinceValue = getParameter(query, "since");

        long since;

        try {
            since = sinceValue == null ? 0 : Long.parseLong(sinceValue);
        } catch (NumberFormatException e) {
            session.close(CloseStatus.BAD_DATA);
            return;
        }

        if (matchId == null || matchId.isBlank() || since < 0) {
            session.close(CloseStatus.BAD_DATA);
            return;
        }

        session.getAttributes().put("matchId", matchId);

        Set<WebSocketSession> matchSessions =
                sessions.computeIfAbsent(
                        matchId,
                        key -> ConcurrentHashMap.newKeySet()
                );

        synchronized (session) {

            if (!session.isOpen()) {
                return;
            }

            matchSessions.add(session);

            var missedBalls =
                    ballRepository.findByMatchIdAndSeqGreaterThanOrderBySeqAsc(
                            matchId,
                            since
                    );

            for (Ball ball : missedBalls) {
                if (!session.isOpen()) {
                    break;
                }

                session.sendMessage(
                        new TextMessage(
                                objectMapper.writeValueAsString(
                                        Map.of(
                                                "type", "ball",
                                                "seq", ball.getSeq(),
                                                "ball", ball
                                        )
                                )
                        )
                );
            }
        }
    }

    public void broadcast(Ball ball) {

        Map<String, Object> message = Map.of(
                "type", "ball",
                "seq", ball.getSeq(),
                "ball", ball
        );

        sendToMatch(ball.getMatchId(), message);
    }

    public void broadcastChat(ChatMessage chatMessage) {

        Map<String, Object> message = Map.of(
                "type", "chat",
                "chat", chatMessage
        );

        sendToMatch(chatMessage.getMatchId(), message);
    }

    private void sendToMatch(
            String matchId,
            Map<String, Object> message) {

        Set<WebSocketSession> matchSessions = sessions.get(matchId);

        if (matchSessions == null) {
            return;
        }

        try {
            String json = objectMapper.writeValueAsString(message);

            for (WebSocketSession session : matchSessions) {

                synchronized (session) {

                    if (session.isOpen()) {
                        try {
                            session.sendMessage(new TextMessage(json));
                        } catch (Exception e) {
                            System.err.println(
                                    "WebSocket send failed: " + e.getMessage()
                            );
                        }
                    }
                }
            }

        } catch (Exception e) {
            System.err.println(
                    "WebSocket broadcast failed: " + e.getMessage()
            );
        }
    }

    @Override
    public void afterConnectionClosed(
            WebSocketSession session,
            CloseStatus status) {

        Object matchId = session.getAttributes().get("matchId");

        if (matchId != null) {

            Set<WebSocketSession> matchSessions =
                    sessions.get(matchId);

            if (matchSessions != null) {

                matchSessions.remove(session);

                if (matchSessions.isEmpty()) {
                    sessions.remove(matchId, matchSessions);
                }
            }
        }
    }

    private String getParameter(String query, String name) {

        if (query == null) {
            return null;
        }

        for (String parameter : query.split("&")) {

            String[] parts = parameter.split("=", 2);

            if (parts.length == 2 && parts[0].equals(name)) {
                return parts[1];
            }
        }

        return null;
    }
}
