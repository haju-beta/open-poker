package com.aprey.jira.plugin.openpoker.api;

import com.aprey.jira.plugin.openpoker.Estimate;
import com.aprey.jira.plugin.openpoker.PokerSession;
import com.aprey.jira.plugin.openpoker.SessionStatus;
import com.aprey.jira.plugin.openpoker.persistence.PersistenceService;
import com.atlassian.jira.issue.Issue;
import com.atlassian.jira.user.ApplicationUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.core.Response;
import org.junit.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class PokerSessionResourceTest {
    private final PersistenceService persistence = mock(PersistenceService.class);
    private final RequestAccess access = mock(RequestAccess.class);
    private final UserConverter converter = mock(UserConverter.class);
    private final HttpServletRequest request = mock(HttpServletRequest.class);
    private final ApplicationUser user = mock(ApplicationUser.class);
    private final Issue issue = mock(Issue.class);
    private final PokerSessionResource resource = new PokerSessionResource(persistence, access, converter);

    @Test
    public void rejectsAnonymousAndInaccessibleRequests() {
        assertEquals(401, resource.get(request).getStatus());
        when(access.currentUser()).thenReturn(user);
        when(request.getParameter("issueId")).thenReturn("TEST-1");
        when(access.visibleIssue(user, "TEST-1")).thenReturn(Optional.empty());
        assertEquals(404, resource.get(request).getStatus());
        verifyNoInteractions(persistence, converter);
    }

    @Test
    public void usesAuthenticatedUserForEstimatorDetails() {
        ApplicationUser estimator = mock(ApplicationUser.class);
        Estimate estimate = mock(Estimate.class);
        UserDTO dto = new UserDTO();
        PokerSession session = PokerSession.builder()
                .status(SessionStatus.IN_PROGRESS)
                .estimates(List.of(estimate))
                .build();
        when(access.currentUser()).thenReturn(user);
        when(request.getParameter("issueId")).thenReturn("OLD-1");
        when(access.visibleIssue(user, "OLD-1")).thenReturn(Optional.of(issue));
        when(issue.getKey()).thenReturn("TEST-1");
        when(persistence.getActiveSession("TEST-1")).thenReturn(Optional.of(session));
        when(estimate.getEstimator()).thenReturn(estimator);
        when(converter.buildUserDto(estimator, user)).thenReturn(dto);

        Response response = resource.get(request);

        assertEquals(200, response.getStatus());
        assertEquals(List.of(dto), ((SessionDTO) response.getEntity()).getEstimators());
        verify(request, never()).getParameter("userId");
    }
}
