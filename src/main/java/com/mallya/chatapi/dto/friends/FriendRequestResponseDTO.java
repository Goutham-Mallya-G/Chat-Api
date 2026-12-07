package com.mallya.chatapi.dto.friends;

import com.mallya.chatapi.enums.RequestStatus;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class FriendRequestResponseDTO {
    private FriendResponseDTO sender;
    private FriendResponseDTO receiver;
    private RequestStatus requestStatus;
}
