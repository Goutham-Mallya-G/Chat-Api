package com.mallya.chatapi.dto.user.presence;

import com.mallya.chatapi.enums.UserStatus;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class PresenceResponseDTO {
    private Long userId;
    private String userName;
    private UserStatus userStatus;
    private LocalDateTime lastSeen;
}
