package com.intor.watchtime.service.auth;

import com.intor.watchtime.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.stereotype.Service;

import java.util.Set;

@Service
@RequiredArgsConstructor
public class UserSessionService {

    private final FindByIndexNameSessionRepository<? extends Session> sessionRepository;

    public int endAllSessions(User user) {
        Set<String> sessionIds = sessionRepository.findByPrincipalName(user.getSubject()).keySet();
        sessionIds.forEach(sessionRepository::deleteById);
        return sessionIds.size();
    }
}
