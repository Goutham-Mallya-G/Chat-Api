package com.mallya.chatapi.service;

import com.mallya.chatapi.dto.friends.FriendRequestResponseDTO;
import com.mallya.chatapi.dto.friends.FriendResponseDTO;
import com.mallya.chatapi.dto.util.UtilDTO;
import com.mallya.chatapi.enums.RequestStatus;
import com.mallya.chatapi.exceptions.FriendRequestException;
import com.mallya.chatapi.exceptions.UserException;
import com.mallya.chatapi.model.FriendRequest;
import com.mallya.chatapi.model.User;
import com.mallya.chatapi.repository.FriendRequestRepository;
import com.mallya.chatapi.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class FriendRequestService {

    private final FriendRequestRepository friendRequestRepository;
    private final UserRepository userRepository;
    private final UtilDTO utilDto;

    public FriendRequestResponseDTO friendRequest(Long id, String email) {
        FriendRequest friendRequest = new FriendRequest();

        User sender = getUserByEmail(email);
        User receiver = getUserById(id);

        if(sender.equals(receiver)){
            throw new FriendRequestException("Cannot send request to yourself");
        }

        if(friendRequestRepository.existsBySenderAndReceiverOrReceiverAndSender(sender,receiver,receiver,sender)){
            throw new FriendRequestException("Duplicate request not acceptable");
        }

        friendRequest.setSender(sender);
        friendRequest.setReceiver(receiver);
        friendRequest.setRequestStatus(RequestStatus.PENDING);

        friendRequestRepository.save(friendRequest);
        return utilDto.convertFriendRequestToFriendRequestResponseDTO(friendRequest);
    }

    public FriendRequestResponseDTO acceptRequest(Long id, String email) {
        User sender = getUserById(id);
        User receiver = getUserByEmail(email);

        FriendRequest friendRequest = friendRequestRepository.findBySenderAndReceiver(sender,receiver)
                                    .orElseThrow(() -> new FriendRequestException("No request found"));

        if(friendRequest.getRequestStatus() != RequestStatus.PENDING){
            throw new FriendRequestException("Request is no longer pending");
        }
        friendRequest.setRequestStatus(RequestStatus.ACCEPTED);
        friendRequestRepository.save(friendRequest);
        return utilDto.convertFriendRequestToFriendRequestResponseDTO(friendRequest);
    }

    public FriendRequestResponseDTO rejectRequest(Long id, String email) {
        User sender = getUserById(id);
        User receiver = getUserByEmail(email);

        FriendRequest friendRequest = friendRequestRepository.findBySenderAndReceiver(sender,receiver)
                .orElseThrow(() -> new FriendRequestException("No request found"));

        if(friendRequest.getRequestStatus() != RequestStatus.PENDING){
            throw new FriendRequestException("Request is no longer pending");
        }

        friendRequest.setRequestStatus(RequestStatus.REJECTED);
        friendRequestRepository.delete(friendRequest);
        return utilDto.convertFriendRequestToFriendRequestResponseDTO(friendRequest);
    }


    public FriendRequestResponseDTO cancelRequest(Long id, String email) {
        User sender = getUserByEmail(email);
        User receiver = getUserById(id);

        FriendRequest friendRequest = friendRequestRepository.findBySenderAndReceiver(sender,receiver)
                .orElseThrow(() -> new FriendRequestException("No request found"));

        if(friendRequest.getRequestStatus() != RequestStatus.PENDING){
            throw new FriendRequestException("Request is no longer pending");
        }

        friendRequest.setRequestStatus(RequestStatus.CANCELLED);
        friendRequestRepository.delete(friendRequest);
        return utilDto.convertFriendRequestToFriendRequestResponseDTO(friendRequest);
    }

    public List<FriendResponseDTO> getAllFriends(String email) {
        User user = getUserByEmail(email);
        List<FriendResponseDTO> list = new ArrayList<>();
        List<FriendRequest> friendsList = friendRequestRepository.findFriends(user);
        for(FriendRequest friendRequest : friendsList){
            if(!friendRequest.getSender().equals(user)){
                list.add(utilDto.convertUserToFriendResponseDTO(friendRequest.getSender()));
            }else if(!friendRequest.getReceiver().equals(user)){
                list.add(utilDto.convertUserToFriendResponseDTO(friendRequest.getReceiver()));

            }
        }
        return list;
    }

    public List<User> getFriends(String email) {
        User user = getUserByEmail(email);

        List<FriendRequest> friendRequests = friendRequestRepository.findFriends(user);
        List<User> friends = new ArrayList<>();

        for (FriendRequest friendRequest : friendRequests) {
            if (friendRequest.getSender().equals(user)) {
                friends.add(friendRequest.getReceiver());
            } else {
                friends.add(friendRequest.getSender());
            }
        }

        return friends;
    }

    public List<FriendRequestResponseDTO> getPendingRequests(String email) {
        User user = getUserByEmail(email);
        List<FriendRequestResponseDTO> list = new ArrayList<>();
        List<FriendRequest> friendsList = friendRequestRepository.findPendingRequests(user);
        for(FriendRequest friendRequest : friendsList){
            list.add(utilDto.convertFriendRequestToFriendRequestResponseDTO(friendRequest));
        }
        return list;
    }

    public List<FriendRequestResponseDTO> getSentRequests(String email) {
        return friendRequestRepository.findBySenderAndRequestStatus(getUserByEmail(email), RequestStatus.PENDING)
                .stream()
                .map(utilDto::convertFriendRequestToFriendRequestResponseDTO)
                .toList();
    }

    private @NonNull User getUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new UserException("No user found"));
    }

    private @NonNull User getUserById(Long id){
        return userRepository.findById(id)
                .orElseThrow(() -> new UserException("No user found"));
    }

}
