package ma.fpl.rdv.dto.response;

public record AdminServiceResponse(Long id, String name, String description, String timezone, boolean active) {
}
