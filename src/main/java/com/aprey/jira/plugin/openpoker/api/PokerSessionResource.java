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

import com.aprey.jira.plugin.openpoker.PokerSession;
import com.aprey.jira.plugin.openpoker.persistence.PersistenceService;
import com.atlassian.jira.issue.Issue;
import com.atlassian.jira.user.ApplicationUser;
import java.util.Optional;
import java.util.stream.Collectors;
import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

@Path("/session/")
public class PokerSessionResource {

    private final PersistenceService sessionService;
    private final RequestAccess requestAccess;
    private final UserConverter userConverter;

    @Inject
    public PokerSessionResource(PersistenceService sessionService, RequestAccess requestAccess,
                                UserConverter userConverter) {
        this.sessionService = sessionService;
        this.requestAccess = requestAccess;
        this.userConverter = userConverter;
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    public Response get(@Context HttpServletRequest request) {
        final ApplicationUser user = requestAccess.currentUser();
        if (user == null) {
            return Response.status(Response.Status.UNAUTHORIZED).build();
        }
        Optional<Issue> issue = requestAccess.visibleIssue(user, request.getParameter("issueId"));
        if (issue.isEmpty()) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }
        Optional<PokerSession> activeSessionOpt = sessionService.getActiveSession(issue.get().getKey());
        if (!activeSessionOpt.isPresent()) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }
        PokerSession activeSession = activeSessionOpt.get();

        SessionDTO sessionDTO = new SessionDTO();
        sessionDTO.setStatus(activeSession.getStatus());
        sessionDTO.setEstimators(activeSession.getEstimates().stream()
                                              .map(e -> userConverter.buildUserDto(e.getEstimator(), user))
                                              .collect(Collectors.toList()));

        return Response.ok(sessionDTO).build();
    }

}
