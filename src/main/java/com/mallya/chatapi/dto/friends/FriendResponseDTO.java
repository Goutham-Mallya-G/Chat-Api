package com.mallya.chatapi.dto.friends;

import java.time.LocalDateTime;
import com.mallya.chatapi.enums.UserStatus;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class FriendResponseDTO {
    private Long id;
    private String username;
    private String email;
    private String profilePic;
    private String about;
    private String name;
    private UserStatus userStatus;
    private LocalDateTime lastSeen;
}
