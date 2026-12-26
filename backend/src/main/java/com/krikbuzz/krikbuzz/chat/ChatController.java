
package com.krikbuzz.krikbuzz.chat;

import com.krikbuzz.krikbuzz.match.MatchWebSocketHandler;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/matches/{matchId}/chat")
public class ChatController {

    private final ChatMessageRepository chatRepository;
    private final MatchWebSocketHandler webSocketHandler;
    private final ChatModerationService moderationService;

    private final Map<String, ConcurrentLinkedDeque<LocalDateTime>>
            messageTimes = new ConcurrentHashMap<>();

    private static final Pattern ABUSIVE_PATTERN =
            Pattern.compile(
                    "\\b(stupid|idiot|moron|fool|loser|dumb)\\b|\\bshut\\s+up\\b",
                    Pattern.CASE_INSENSITIVE
            );

    public ChatController(
            ChatMessageRepository chatRepository,
            MatchWebSocketHandler webSocketHandler,
            ChatModerationService moderationService) {

        this.chatRepository = chatRepository;
        this.webSocketHandler = webSocketHandler;
        this.moderationService = moderationService;
    }

    @GetMapping
    public List<ChatMessage> getMessages(
            @PathVariable String matchId) {

        return chatRepository
                .findTop50ByMatchIdOrderByCreatedAtDesc(matchId);
    }

    @PostMapping
    public ChatMessage sendMessage(
            @PathVariable String matchId,
            @RequestBody ChatRequest request,
            Principal principal) {

        if (principal == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Please login first"
            );
        }

        if (request.text() == null ||
                request.text().isBlank() ||
                request.text().length() > 500) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Message must contain 1 to 500 characters"
            );
        }

        String email = principal.getName();

        moderationService.checkMessage(request.text().trim());

        ConcurrentLinkedDeque<LocalDateTime> times =
                messageTimes.computeIfAbsent(
                        email,
                        key -> new ConcurrentLinkedDeque<>()
                );

        synchronized (times) {

            LocalDateTime now = LocalDateTime.now();
            LocalDateTime cutoff = now.minusSeconds(10);

            while (!times.isEmpty() &&
                    !times.peekFirst().isAfter(cutoff)) {
                times.pollFirst();
            }

            if (times.size() >= 5) {
                throw new ResponseStatusException(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "Maximum 5 messages allowed in 10 seconds"
                );
            }

            times.addLast(now);
        }

        ChatMessage message = new ChatMessage(
                matchId,
                email,
                request.text().trim()
        );

        ChatMessage savedMessage = chatRepository.save(message);

        webSocketHandler.broadcastChat(savedMessage);

        return savedMessage;
    }

    @DeleteMapping("/cleanup")
    public Map<String, Object> cleanupAbusiveMessages(
            @PathVariable String matchId) {

        List<ChatMessage> abusiveMessages =
                chatRepository.findByMatchId(matchId)
                        .stream()
                        .filter(message ->
                                ABUSIVE_PATTERN.matcher(
                                        message.getText()
                                ).find()
                        )
                        .toList();

        chatRepository.deleteAll(abusiveMessages);

        return Map.of(
                "message", "Abusive messages removed successfully",
                "deletedCount", abusiveMessages.size()
        );
    }

    public record ChatRequest(String text) {
    }
}
