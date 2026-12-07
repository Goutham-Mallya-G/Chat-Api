package com.mallya.chatapi.dto.message;

import java.time.LocalDateTime;

import lombok.Data;

@Data
public class MessageResponseDTO {

    private Long id;

    private String content;

    private Long senderId;

    private String senderName;

    private LocalDateTime createdAt;

    private Long conversationID;
}
