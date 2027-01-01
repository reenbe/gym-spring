package app.web.dto;

import app.service.SessionDetails;

import java.util.List;

public record SessionDetailsResponse(int id, String name, int capacity, String room, int freePlaces,
                                     List<MemberResponse> members) {

    public static SessionDetailsResponse from(SessionDetails d) {
        var s = d.session();
        return new SessionDetailsResponse(s.getId(), s.getName(), s.getCapacity(), s.getRoom(),
                s.getFreePlaces(), d.members().stream().map(MemberResponse::from).toList());
    }
}
