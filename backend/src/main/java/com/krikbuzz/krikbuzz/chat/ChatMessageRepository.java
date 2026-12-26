
package com.krikbuzz.krikbuzz.chat;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ChatMessageRepository
        extends JpaRepository<ChatMessage, Long> {

    List<ChatMessage> findTop50ByMatchIdOrderByCreatedAtDesc(
            String matchId
    );

    List<ChatMessage> findByMatchId(String matchId);
}
