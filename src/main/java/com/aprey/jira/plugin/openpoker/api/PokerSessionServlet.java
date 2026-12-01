/*
 * Copyright (C) 2021  Andriy Preizner
 *
 * This file is a part of Open Poker jira plugin
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.aprey.jira.plugin.openpoker.api;

import com.aprey.jira.plugin.openpoker.persistence.PersistenceService;
import com.aprey.jira.plugin.openpoker.PokerRequestException;
import com.atlassian.jira.issue.Issue;
import com.atlassian.jira.security.xsrf.XsrfTokenGenerator;
import com.atlassian.jira.user.ApplicationUser;
import com.google.common.collect.ImmutableMap;
import java.io.IOException;
import java.util.Optional;
import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import static com.google.common.base.Preconditions.checkNotNull;

public class PokerSessionServlet extends HttpServlet {

    private final PersistenceService persistenceService;
    private final ImmutableMap<SessionAction, ActionProcessor> actionProcessorMap;
    private final RequestAccess requestAccess;
    private final XsrfTokenGenerator xsrfTokenGenerator;

    @Inject
    public PokerSessionServlet(PersistenceService persistenceService, ApplyVoteProcessor applyVoteProcessor,
                               RequestAccess requestAccess, XsrfTokenGenerator xsrfTokenGenerator) {
        this.persistenceService = checkNotNull(persistenceService);
        this.requestAccess = checkNotNull(requestAccess);
        this.xsrfTokenGenerator = checkNotNull(xsrfTokenGenerator);
        this.actionProcessorMap = ImmutableMap.<SessionAction, ActionProcessor>builder()
                .put(SessionAction.START_SESSION, new StartSessionProcessor())
                .put(SessionAction.STOP_SESSION, new StopSessionProcessor())
                .put(SessionAction.VOTE, new VoteProcessor())
                .put(SessionAction.RE_ESTIMATE, new StartSessionProcessor())
                .put(SessionAction.CANCEL, new DeleteSessionProcessor())
                .put(SessionAction.APPLY_ESTIMATE, applyVoteProcessor)
                .build();
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        ApplicationUser user = requestAccess.currentUser();
        if (user == null) {
            resp.sendError(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }
        String token = req.getParameter(XsrfTokenGenerator.TOKEN_WEB_PARAMETER_KEY);
        if (token == null || !xsrfTokenGenerator.generatedByAuthenticatedUser(token)
                || !xsrfTokenGenerator.validateToken(req, token)) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<Issue> issue = requestAccess.visibleIssue(user, req.getParameter("issueId"));
        if (issue.isEmpty()) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<SessionAction> action = SessionAction.getAction(req.getParameter("action"));
        if (action.isEmpty()) {
            resp.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        try {
            actionProcessorMap.get(action.get()).process(persistenceService, req, issue.get().getKey(), user);
        } catch (PokerRequestException e) {
            resp.sendError(e.getStatus(), e.getMessage());
            return;
        } catch (NumberFormatException e) {
            resp.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        resp.sendRedirect(req.getContextPath() + "/browse/" + issue.get().getKey());
    }
}
