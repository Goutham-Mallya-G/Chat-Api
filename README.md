# Chat-Api

A real-time one-to-one chat backend built with **Java 21 and Spring Boot**. The application provides secure REST APIs for authentication, user management, friendships, conversations, and message history, along with **JWT-authenticated WebSocket/STOMP messaging** for real-time communication and friend-only online presence.

## Features

* **JWT Authentication** — Stateless registration and login with BCrypt password hashing.
* **User Management** — View and update profiles, change passwords, and delete accounts.
* **Friend System** — Send, accept, reject, cancel, and list friend requests.
* **One-to-One Conversations** — Create or retrieve private conversations between users.
* **Real-Time Messaging** — Instant message delivery using WebSockets and STOMP.
* **WebSocket Authentication** — JWT validation through a custom STOMP `ChannelInterceptor`.
* **Message Persistence** — Messages are stored in PostgreSQL before being broadcast.
* **Message History** — Paginated retrieval of conversation messages.
* **Real-Time Presence** — Track online/offline users through WebSocket session lifecycle events.
* **Last Seen** — Store the timestamp when a user disconnects.
* **Friend-Only Presence Updates** — Online/offline changes are delivered only to the user's friends.
* **Input Validation** — Request validation using Jakarta Bean Validation.
* **Centralized Exception Handling** — Consistent error responses for validation and business logic failures.

---

## Tech Stack

| Technology            | Purpose                               |
| --------------------- | ------------------------------------- |
| **Java 21**           | Primary programming language          |
| **Spring Boot**       | Backend application framework         |
| **Spring Security**   | REST API and WebSocket security       |
| **JWT / JJWT**        | Authentication and token generation   |
| **Spring Data JPA**   | Database access and ORM               |
| **PostgreSQL**        | Persistent relational database        |
| **WebSocket / STOMP** | Real-time bidirectional communication |
| **Maven**             | Build and dependency management       |
| **Lombok**            | Boilerplate reduction                 |

---

# Architecture

The application follows a layered architecture:

```mermaid
flowchart TD
    Client[Client]

    Client --> Security[Spring Security]
    Security --> Controller[REST Controllers]

    Client --> WS[WebSocket / STOMP]
    WS --> Interceptor[WebSocketAuthChannelInterceptor]
    Interceptor --> STOMP[STOMP Controllers]

    Controller --> Service[Service Layer]
    STOMP --> Service

    Service --> Repository[Repository Layer]
    Repository --> DB[(PostgreSQL)]

    Service --> Broker[SimpMessagingTemplate]
    Broker --> Client
```

### Main Layers

* **Controller Layer** — Handles REST requests and STOMP messages.
* **Security Layer** — Handles JWT authentication and authorization.
* **Interceptor Layer** — Authenticates STOMP `CONNECT`, `SUBSCRIBE`, and `SEND` frames.
* **Service Layer** — Contains application and business logic.
* **Repository Layer** — Handles PostgreSQL persistence through Spring Data JPA.
* **WebSocket Broker** — Routes real-time messages to subscribed clients.

---

# Application Flow

## REST Authentication

```text
Client
  ↓
POST /auth/login
  ↓
AuthenticationController
  ↓
AuthenticationService
  ↓
Spring Security AuthenticationManager
  ↓
BCrypt Password Verification
  ↓
JWT Generation
  ↓
JWT returned to Client
```

Protected REST requests then use:

```text
Authorization: Bearer <JWT>
```

---

# Real-Time Messaging Flow

```text
Client
  ↓
WebSocket CONNECT /ws
  ↓
WebSocketAuthChannelInterceptor
  ↓
Validate JWT
  ↓
Set authenticated Principal
  ↓
SUBSCRIBE /topic/conversations/{conversationId}
  ↓
SEND /app/chat.send
  ↓
ChatController
  ↓
MessageService
  ↓
Save Message to PostgreSQL
  ↓
SimpMessagingTemplate
  ↓
/topic/conversations/{conversationId}
  ↓
Subscribed Clients
```

Messages are persisted **before** they are broadcast.

This ensures that a message isn't delivered as successfully sent if persistence fails.

---

# Real-Time Presence Flow

The application uses Spring WebSocket session lifecycle events to track user presence.

## User Goes Online

```text
WebSocket CONNECT
      ↓
JWT Authentication
      ↓
SessionConnectedEvent
      ↓
WebSocketEventListener
      ↓
UserService.setUserOnline()
      ↓
User status = ONLINE
      ↓
Save to PostgreSQL
      ↓
Find Friends
      ↓
Send Presence Update
      ↓
Friends receive real-time notification
```

## User Goes Offline

```text
WebSocket DISCONNECT
      ↓
SessionDisconnectEvent
      ↓
WebSocketEventListener
      ↓
UserService.setUserOffline()
      ↓
User status = OFFLINE
      ↓
Update lastSeen
      ↓
Save to PostgreSQL
      ↓
Find Friends
      ↓
Send Presence Update
```

Presence updates use **user-specific destinations** rather than broadcasting to every connected client.

### Server

```java
messagingTemplate.convertAndSendToUser(
        friend.getEmail(),
        "/queue/presence",
        presenceDTO
);
```

### Client

```javascript
client.subscribe(
    "/user/queue/presence",
    message => console.log(message.body)
);
```

This ensures that only relevant users receive presence updates.

---

# WebSocket Documentation

## Endpoint

```text
ws://<host>:<port>/ws
```

The client must provide a valid JWT during the STOMP `CONNECT` frame.

Example:

```text
CONNECT
Authorization: Bearer <JWT>
```

The custom `WebSocketAuthChannelInterceptor` validates the token and sets the authenticated `Principal` for the WebSocket session.

---

## STOMP Destinations

| Destination | Purpose                                          |
| ----------- | ------------------------------------------------ |
| `/app`      | Routes messages to application/STOMP controllers |
| `/topic`    | Broadcast messages to subscribers                |
| `/queue`    | Queue-based messaging                            |
| `/user`     | User-specific destinations                       |

### Chat Messages

Subscribe (participants only):

```text
/topic/conversations/{conversationId}
```

Send:

```text
/app/chat.send
```

### Presence

Client subscribes to:

```text
/user/queue/presence
```

Server sends using:

```java
convertAndSendToUser(
    username,
    "/queue/presence",
    payload
);
```

---

# Example Message

### Send

Destination:

```text
/app/chat.send
```

Payload:

```json
{
  "conversationId": 123,
  "content": "Hello, world!"
}
```

### Receive

Destination:

```text
/topic/conversations/123
```

Example response:

```json
{
  "id": 9,
  "conversationID": 123,
  "senderName": "John Wick",
  "content": "Hello, world!",
  "createdAt": "2026-07-29T23:31:16"
}
```

---

# Presence Example

When a friend comes online:

```json
{
  "userId": 6,
  "userName": "Alice Smith",
  "userStatus": "ONLINE",
  "lastSeen": "2026-07-29T23:44:34"
}
```

When the friend disconnects:

```json
{
  "userId": 6,
  "userName": "Alice Smith",
  "userStatus": "OFFLINE",
  "lastSeen": "2026-07-29T23:44:48"
}
```

---

# REST API

## Authentication

### `POST /auth/register`

Register a new user.

**Authentication:** Not required

Example body:

```json
{
  "email": "alice@gmail.com",
  "username": "alice",
  "password": "password",
  "name": "Alice Smith"
}
```

### `POST /auth/login`

Authenticate a user and receive a JWT.

**Authentication:** Not required

---

# Users

### `GET /users/me`

Retrieve the authenticated user's profile.

**Authentication:** JWT required

### `PUT /users/profile`

Update profile information such as name, about, or profile picture.

**Authentication:** JWT required

### `PATCH /users/password`

Change the authenticated user's password.

**Authentication:** JWT required

### `DELETE /users`

Delete the authenticated user's account.

**Authentication:** JWT required

---

# User Search

### `GET /users/search?q=name`

Find users by name or username (up to 20).

---

# Friends

### `GET /friends`

Retrieve accepted friends.

### `GET /friends/requests`

Retrieve pending incoming friend requests.

### `GET /friends/requests/sent`

Retrieve pending outgoing friend requests.

### `POST /friends/request/{id}`

Send a friend request to another user.

### `PUT /friends/request/{id}/accept`

Accept a friend request.

### `PUT /friends/request/{id}/reject`

Reject a friend request.

### `DELETE /friends/request/{id}/cancel`

Cancel an outgoing friend request.

All friend endpoints require JWT authentication.

---

# Conversations

### `GET /conversations`

Retrieve conversations belonging to the authenticated user.

### `POST /conversations/{id}`

Create or retrieve an existing one-to-one conversation with the specified user.

---

# Messages

### `POST /messages`

Send a message through the REST API.

This acts as a REST fallback alongside WebSocket messaging.

Example:

```json
{
  "conversationId": 123,
  "content": "Hello!"
}
```

### `GET /messages/{conversationId}?page=0&size=10`

Retrieve paginated message history for a conversation, newest first (page 0 holds the latest messages).

---

# Database Design

The application uses PostgreSQL with entities managed through Spring Data JPA.

```mermaid
erDiagram

    User {
        Long id PK
        String username
        String email
        String password
        String name
        UserStatus userStatus
        LocalDateTime lastSeen
    }

    FriendRequest {
        Long id PK
        Long sender_id FK
        Long receiver_id FK
        RequestStatus requestStatus
        LocalDateTime createdAt
        LocalDateTime updatedAt
    }

    Conversation {
        Long id PK
        LocalDateTime createdAt
    }

    Message {
        Long id PK
        Long conversation_id FK
        Long sender_id FK
        String content
        LocalDateTime createdAt
    }

    User ||--o{ FriendRequest : sends
    User ||--o{ FriendRequest : receives

    User ||--o{ Message : sends
    Conversation ||--o{ Message : contains

    User }o--o{ Conversation : participates
```

---

# Security

## Stateless Authentication

REST APIs use:

```text
SessionCreationPolicy.STATELESS
```

No server-side HTTP session is used for REST authentication.

## JWT Authentication

Protected REST requests require:

```text
Authorization: Bearer <JWT>
```

The JWT contains the authenticated user's identity and is validated by the security layer.

## WebSocket Authentication

WebSocket connections are authenticated separately through a custom `ChannelInterceptor`.

The interceptor:

1. Reads the JWT from the STOMP `CONNECT` frame.
2. Validates the token.
3. Loads the user.
4. Creates the authenticated Principal.
5. Associates the Principal with the WebSocket session.

This allows authenticated user destinations such as:

```text
/user/queue/presence
```

to work correctly.

## Password Security

Passwords are securely **hashed using BCrypt** before being persisted.

---

# Validation & Error Handling

The application uses Jakarta Bean Validation for validating incoming requests.

Examples include:

* Required fields
* Email validation
* Password validation
* Message content validation

Application-specific exceptions are handled centrally to provide consistent error responses.

---

# Design Decisions

### JWT Authentication for WebSockets

Instead of relying only on HTTP authentication, the application explicitly authenticates STOMP connections through a custom `ChannelInterceptor`.

This ensures WebSocket messages and subscriptions are associated with an authenticated user.

### Message Persistence Before Broadcasting

Messages are saved to PostgreSQL before being broadcast through the STOMP broker.

```text
Receive
  ↓
Validate
  ↓
Save
  ↓
Broadcast
```

### User-Specific Presence

Presence updates are delivered only to the user's friends using:

```java
convertAndSendToUser()
```

rather than broadcasting presence information to every connected user.

### Paginated Message History

Message history is retrieved using Spring Data pagination to avoid loading an entire conversation into memory.

### Layered Architecture

Controllers, services, repositories, security, and WebSocket components have separate responsibilities to keep the application maintainable.

---

# Project Structure

```text
src/main/java/com/mallya/chatapi
│
├── config
├── controller
├── dto
├── enums
├── exception
├── model
├── repository
├── security
├── service
├── util
└── websocket
```

---

# Setup

## Prerequisites

* Java 21
* Maven
* PostgreSQL

## Database

Create a PostgreSQL database:

```sql
CREATE DATABASE chatapp;
```

Configure the database in:

```text
src/main/resources/application.properties
```

Example:

```properties
spring.datasource.url=jdbc:postgresql://localhost:5432/chatapp
spring.datasource.username=your_username
spring.datasource.password=your_password

spring.jpa.hibernate.ddl-auto=update
```

### JWT Configuration

```properties
jwt.secret=your_super_secret_jwt_signing_key
jwt.expiration=3600000
```

Never commit real database credentials or JWT secrets to the repository.

---

# Running the Application

Clone the repository:

```bash
git clone https://github.com/Goutham-Mallya-G/Chat-Api.git
```

Move into the project:

```bash
cd Chat-Api
```

Run using Maven:

```bash
./mvnw spring-boot:run
```

On Windows:

```bash
mvnw.cmd spring-boot:run
```

The application will start on the configured Spring Boot port.

---

# Development Progress

The project has been developed incrementally:

```text
Phase 0  → Project Setup
Phase 1  → Authentication
Phase 2  → User Management
Phase 3  → Friend System
Phase 4  → One-to-One Conversations
Phase 5  → WebSocket / STOMP
Phase 6  → Real-Time Messaging
Phase 7  → Online Presence & Last Seen
```

Current implementation includes:

* REST authentication
* JWT security
* User management
* Friend requests
* One-to-one conversations
* Persistent messaging
* STOMP WebSockets
* WebSocket JWT authentication
* Online/offline presence
* Last seen
* Friend-only presence notifications

---

# Future Improvements

The project can be extended with:

* **Read Receipts** — Sent, Delivered, and Read message states.
* **Typing Indicators** — Real-time typing events.
* **Media Uploads** — Images and files.
* **Message Search** — Search by text, date, or sender.
* **Group Chat** — Group conversations and member management.
* **Notifications** — Real-time message and friend notifications.
* **Message Editing** — Edit previously sent messages.
* **Message Deletion** — Soft-delete messages.
* **Replies** — Reply to individual messages.
* **Emoji Reactions** — React to messages.
* **Pinned Messages** — Pin and unpin important messages.
* **Refresh Tokens** — Improve JWT lifecycle management.
* **Rate Limiting** — Protect APIs from abuse.
* **Redis** — Cache frequently accessed data and manage distributed presence.
* **Multi-Device Presence** — Track multiple WebSocket sessions so a user is marked offline only after their final active session disconnects.
* **Testing** — Expand JUnit, Mockito, MockMvc, and integration-test coverage.
* **Docker** — Containerize the application and PostgreSQL using Docker Compose.
* **Swagger / OpenAPI** — Provide interactive API documentation.

---

# Author

**Goutham Mallya G**

Backend-focused developer building applications with Java, Spring Boot, REST APIs, PostgreSQL, WebSockets, and related backend technologies.
