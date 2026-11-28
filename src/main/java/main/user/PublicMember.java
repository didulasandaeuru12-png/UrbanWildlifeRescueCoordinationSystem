package main.user;

public class PublicMember extends Reporter {
    private final String memberId;

    public PublicMember(String memberId, String contactNumber) {
        super(memberId, contactNumber);
        this.memberId = memberId.trim();
    }

    public String getMemberId() {
        return memberId;
    }

    public String getMemberDetails() {
        return "Public member " + memberId + " (" + getContactNumber() + ")";
    }
}
