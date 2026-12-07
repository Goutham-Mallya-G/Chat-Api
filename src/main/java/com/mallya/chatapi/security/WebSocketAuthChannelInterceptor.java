package com.mallya.chatapi.security;

import java.util.regex.Pattern;
import java.util.regex.Matcher;
import java.security.Principal;
import org.springframework.security.access.AccessDeniedException;
import com.mallya.chatapi.service.ConversationService;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class WebSocketAuthChannelInterceptor implements ChannelInterceptor {
    private final JwtService jwtService;
    private final UserDetailsService userDetailsService;
    private final ConversationService conversationService;

    private static final Pattern CONVERSATION_TOPIC = Pattern.compile("/topic/conversations/(\\d{1,18})");

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel){

        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        StompCommand command = accessor.getCommand();

        if (StompCommand.CONNECT.equals(command)) {
            accessor.setUser(authenticate(accessor.getFirstNativeHeader("Authorization")));
        } else if (StompCommand.SUBSCRIBE.equals(command)) {
            authorizeSubscription(accessor.getDestination(), accessor.getUser());
        } else if (StompCommand.SEND.equals(command)) {
            String destination = accessor.getDestination();
            if (accessor.getUser() == null || destination == null || !destination.startsWith("/app/")) {
                throw new AccessDeniedException("Not allowed to send here");
            }
        }
        return message;
    }

    private UsernamePasswordAuthenticationToken authenticate(String authHeader) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            throw new AccessDeniedException("Missing token");
        }
        String token = authHeader.substring(7);
        UserDetails userDetails = userDetailsService.loadUserByUsername(jwtService.extractUsername(token));
        if (!jwtService.isTokenValid(token, userDetails)) {
            throw new AccessDeniedException("Invalid token");
        }
        return new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
    }

    private void authorizeSubscription(String destination, Principal user) {
        if (user != null && destination != null) {
            if (destination.equals("/user/queue/presence")) {
                return;
            }
            Matcher matcher = CONVERSATION_TOPIC.matcher(destination);
            if (matcher.matches() && conversationService.isParticipant(Long.valueOf(matcher.group(1)), user.getName())) {
                return;
            }
        }
        throw new AccessDeniedException("Not allowed to subscribe here");
    }

}

