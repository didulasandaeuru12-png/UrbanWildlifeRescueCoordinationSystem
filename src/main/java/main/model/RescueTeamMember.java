package main.model;

import java.util.Objects;

public class RescueTeamMember {
    private String memberId;
    private String name;
    private String position;
    private String phoneNumber;

    public RescueTeamMember(
            String memberId,
            String name,
            String position,
            String phoneNumber
    ) {
        setMemberId(memberId);
        setName(name);
        setPosition(position);
        setPhoneNumber(phoneNumber);
    }

    public synchronized boolean validateMember() {
        return memberId != null && !memberId.trim().isEmpty()
                && name != null && !name.trim().isEmpty()
                && position != null && !position.trim().isEmpty()
                && phoneNumber != null && !phoneNumber.trim().isEmpty();
    }

    public synchronized String getMemberId() {
        return memberId;
    }

    public synchronized void setMemberId(String memberId) {
        if (memberId == null || memberId.trim().isEmpty()) {
            throw new IllegalArgumentException("Team member ID cannot be empty.");
        }
        this.memberId = memberId.trim();
    }

    public synchronized String getName() {
        return name;
    }

    public synchronized void setName(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Team member name cannot be empty.");
        }
        this.name = name.trim();
    }

    public synchronized String getPosition() {
        return position;
    }

    public synchronized void setPosition(String position) {
        if (position == null || position.trim().isEmpty()) {
            throw new IllegalArgumentException("Team member position cannot be empty.");
        }
        this.position = position.trim();
    }

    public synchronized String getPhoneNumber() {
        return phoneNumber;
    }

    public synchronized void setPhoneNumber(String phoneNumber) {
        if (phoneNumber == null || phoneNumber.trim().isEmpty()) {
            throw new IllegalArgumentException("Team member phone number cannot be empty.");
        }
        this.phoneNumber = phoneNumber.trim();
    }

    public synchronized String getMemberDetails() {
        return "Member ID: " + memberId + ", Name: " + name
                + ", Position: " + position + ", Phone: " + phoneNumber;
    }

    @Override
    public synchronized String toString() {
        return name + " (Member ID: " + memberId
                + ", Position: " + position
                + ", Phone: " + phoneNumber + ")";
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) {
            return true;
        }
        if (!(object instanceof RescueTeamMember)) {
            return false;
        }
        RescueTeamMember other = (RescueTeamMember) object;
        return Objects.equals(memberId, other.memberId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(memberId);
    }
}
