package com.mallya.chatapi.websocket;

import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;
import com.mallya.chatapi.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.security.Principal;

@Component
@RequiredArgsConstructor
public class WebSocketEventListener{

    private final UserService userService;
    // session id -> email, so a user stays online until their last tab closes
    private final Map<String, String> sessions = new ConcurrentHashMap<>();

    @EventListener
    public void handleWebsocketConnectListener(SessionConnectedEvent event){
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        Principal principal = accessor.getUser();
        if (principal != null) {
            sessions.put(accessor.getSessionId(), principal.getName());
            userService.setUserOnline(principal.getName());
        }
    }

    @EventListener
    public void handleWebsocketDisconnectListener(SessionDisconnectEvent event){
        String email = sessions.remove(event.getSessionId());
        if (email != null && !sessions.containsValue(email)) {
            userService.setUserOffline(email);
        }
    }
}
