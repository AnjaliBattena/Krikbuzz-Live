
package com.krikbuzz.krikbuzz.match;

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
        long since = sinceValue == null ? 0 : Long.parseLong(sinceValue);

        if (matchId == null || matchId.isBlank()) {
            session.close(CloseStatus.BAD_DATA);
            return;
        }

        session.getAttributes().put("matchId", matchId);

        sessions.computeIfAbsent(
                matchId,
                key -> ConcurrentHashMap.newKeySet()
        ).add(session);

        var missedBalls =
                ballRepository.findByMatchIdAndSeqGreaterThanOrderBySeqAsc(
                        matchId, since);

        for (Ball ball : missedBalls) {
            session.sendMessage(
                    new TextMessage(objectMapper.writeValueAsString(
                            Map.of("type", "ball", "ball", ball)
                    ))
            );
        }
    }

    public void broadcast(Ball ball) {

        Set<WebSocketSession> matchSessions =
                sessions.get(ball.getMatchId());

        if (matchSessions == null) {
            return;
        }

        try {
            String message = objectMapper.writeValueAsString(
                    Map.of("type", "ball", "ball", ball)
            );

            for (WebSocketSession session : matchSessions) {

                if (session.isOpen()) {
                    synchronized (session) {
                        session.sendMessage(new TextMessage(message));
                    }
                }
            }

        } catch (Exception e) {
            System.err.println(
                    "WebSocket broadcast failed: " + e.getMessage());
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
                    sessions.remove(matchId);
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
