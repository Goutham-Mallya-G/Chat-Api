package com.mallya.chatapi.service;

import com.mallya.chatapi.dto.friends.FriendResponseDTO;
import com.mallya.chatapi.dto.friends.FriendResponseDTO;
import com.mallya.chatapi.dto.user.UpdatePasswordRequestDTO;
import com.mallya.chatapi.dto.user.UserResponseDTO;
import com.mallya.chatapi.dto.user.UserUpdateRequestDTO;
import com.mallya.chatapi.dto.user.presence.PresenceResponseDTO;
import com.mallya.chatapi.dto.util.UtilDTO;
import com.mallya.chatapi.enums.UserStatus;
import com.mallya.chatapi.exceptions.UserException;
import com.mallya.chatapi.model.User;
import com.mallya.chatapi.repository.UserRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final FriendRequestService friendRequestService;
    private final PasswordEncoder passwordEncoder;
    private final UtilDTO utilDTO;
    private final SimpMessagingTemplate messagingTemplate;

    public UserResponseDTO getUser(String email) {
        User user = getUserByEmail(email);
        return utilDTO.convertUserToUserResponseDTO(user);
    }

    public List<FriendResponseDTO> searchUsers(String query, String email) {
        if (query.isBlank()) {
            return List.of();
        }
        User me = getUserByEmail(email);
        return userRepository.findTop20ByUsernameContainingIgnoreCaseOrNameContainingIgnoreCase(query.trim(), query.trim())
                .stream()
                .filter(user -> !user.equals(me))
                .map(user -> {
                    FriendResponseDTO dto = new FriendResponseDTO();
                    dto.setId(user.getId());
                    dto.setName(user.getName());
                    dto.setUsername(user.getUsername());
                    dto.setProfilePic(user.getProfilePic());
                    return dto;
                })
                .toList();
    }

    public UserResponseDTO updateUser(@Valid UserUpdateRequestDTO requestDTO, String email) {
        User user = getUserByEmail(email);

        if(requestDTO.getName() != null){
            user.setName(requestDTO.getName());
        }

        if(requestDTO.getAbout() != null){
            user.setAbout(requestDTO.getAbout());
        }

        if(requestDTO.getProfilePic() != null){
            user.setProfilePic(requestDTO.getProfilePic());
        }

        return utilDTO.convertUserToUserResponseDTO(userRepository.save(user));
    }

    public Map<String, String> changeUserPassword(@Valid UpdatePasswordRequestDTO requestDTO, String email) {
        User user = getUserByEmail(email);
        if(!passwordEncoder.matches(requestDTO.getCurrentPassword(), user.getPassword())){
            throw new UserException("Invalid current password");

        }
        if(passwordEncoder.matches(requestDTO.getNewPassword(), user.getPassword())){
            throw new UserException("New password cannot be the same as old password");
        }

        String newHashedPassword = passwordEncoder.encode(requestDTO.getNewPassword());
        user.setPassword(newHashedPassword);
        userRepository.save(user);

        return Map.of("Message","Password updated");


    }

    public Map<String, String> deleteUser(String email) {
        User user = getUserByEmail(email);
        userRepository.delete(user);
        return Map.of("Message","User deleted");
    }

    private User getUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new UserException("No user found"));
    }

    public void setUserOnline(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UserException("No user found"));

        user.setUserStatus(UserStatus.ONLINE);

        userRepository.save(user);
        notifyFriends(user);
    }

    public void setUserOffline(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UserException("No user found"));

        user.setUserStatus(UserStatus.OFFLINE);
        user.setLastSeen(LocalDateTime.now());

        userRepository.save(user);

        notifyFriends(user);
    }

    private void notifyFriends(User user) {
        PresenceResponseDTO dto = utilDTO.convertUserToPresenceResponseDTO(user);

        List<User> friends = friendRequestService.getFriends(user.getEmail());

        for (User friend : friends) {
            messagingTemplate.convertAndSendToUser(friend.getEmail(), "/queue/presence", dto);
        }
    }
}
