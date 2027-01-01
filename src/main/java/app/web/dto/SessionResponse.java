package app.web.dto;

import app.domain.Member;
import app.service.SessionDetails;

import java.util.List;

public record SessionResponse(int id, String name, int capacity, String room, int freePlaces,
                              List<Integer> memberIds) {

    public static SessionResponse from(SessionDetails details) {
        var s = details.session();
        return new SessionResponse(s.getId(), s.getName(), s.getCapacity(), s.getRoom(),
                s.getFreePlaces(), details.members().stream().map(Member::getId).toList());
    }
}
