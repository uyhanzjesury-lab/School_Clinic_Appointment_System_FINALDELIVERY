package com.scc.dao;

import com.scc.model.Appointment;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class AppointmentDao {
    private final ActivityLogDao logDao = new ActivityLogDao();

    private static final String SELECT_BASE = """
            SELECT id, user_id, patient_name, treatment_type, symptoms,
                   appointment_date, appointment_time, status, COALESCE(treatment_notes, 'None') AS treatment_notes
            FROM appointments
            """;

    public boolean bookAppointment(int userId, String patientName, String treatmentType,
                                   String symptoms, String date, String time) {
        String sql = """
                INSERT INTO appointments (user_id, patient_name, treatment_type, symptoms,
                                          appointment_date, appointment_time, status, treatment_notes)
                VALUES (?, ?, ?, ?, ?, ?, 'PENDING', 'None')
                """;
        boolean inserted = false;

        try (Connection conn = ClinicdatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, userId);
            pstmt.setString(2, patientName.trim());
            pstmt.setString(3, treatmentType.trim());
            pstmt.setString(4, symptoms.trim());
            pstmt.setString(5, date.trim());
            pstmt.setString(6, time.trim());
            inserted = pstmt.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("Error booking appointment [" + e.getErrorCode() + "]: " + e.getMessage());
            return false;
        }

        if (inserted) {
            logDao.logAction(userId, "APPOINTMENT_BOOKED",
                    "Patient " + patientName + " requested " + treatmentType + " on " + date + " at " + time);
        }
        return inserted;
    }

    public List<Appointment> getAppointmentsByUserId(int userId) {
        List<Appointment> list = new ArrayList<>();
        String sql = SELECT_BASE + " WHERE user_id = ? ORDER BY id DESC";

        try (Connection conn = ClinicdatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, userId);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            System.err.println("Error fetching user appointments [" + e.getErrorCode() + "]: " + e.getMessage());
        }
        return list;
    }

    public List<Appointment> getPendingAppointments() {
        List<Appointment> list = new ArrayList<>();
        String sql = SELECT_BASE + " WHERE UPPER(status) = 'PENDING' ORDER BY id ASC";

        try (Connection conn = ClinicdatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
        } catch (SQLException e) {
            System.err.println("Error fetching pending appointments [" + e.getErrorCode() + "]: " + e.getMessage());
        }
        return list;
    }

    public List<Appointment> getAllAppointments() {
        List<Appointment> list = new ArrayList<>();
        String sql = SELECT_BASE + " ORDER BY id DESC";

        try (Connection conn = ClinicdatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
        } catch (SQLException e) {
            System.err.println("Error fetching all appointments [" + e.getErrorCode() + "]: " + e.getMessage());
        }
        return list;
    }

    public boolean approvePendingAppointment(int appointmentId, String notes, int staffUserId) {
        String sql = """
                UPDATE appointments
                SET status = 'APPROVED',
                    treatment_notes = ?
                WHERE id = ? AND UPPER(status) = 'PENDING'
                """;
        int rowsAffected = 0;

        try (Connection conn = ClinicdatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, notes.trim());
            pstmt.setInt(2, appointmentId);
            rowsAffected = pstmt.executeUpdate();
        } catch (SQLException e) {
            System.err.println("Error approving appointment [" + e.getErrorCode() + "]: " + e.getMessage());
            return false;
        }

        if (rowsAffected > 0) {
            logDao.logAction(staffUserId, "APPOINTMENT_APPROVED",
                    "Approved Appointment #" + appointmentId + " (" + notes.trim() + ")");
            return true;
        }
        return false;
    }

    public boolean updateAppointmentTreatment(int appointmentId, String newStatus,
                                              String treatmentNotes, int staffUserId) {
        String sql = "UPDATE appointments SET status = ?, treatment_notes = ? WHERE id = ?";
        int rowsAffected = 0;

        try (Connection conn = ClinicdatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, newStatus.trim().toUpperCase());
            pstmt.setString(2, treatmentNotes.trim());
            pstmt.setInt(3, appointmentId);
            rowsAffected = pstmt.executeUpdate();
        } catch (SQLException e) {
            System.err.println("Error updating appointment [" + e.getErrorCode() + "]: " + e.getMessage());
            return false;
        }

        if (rowsAffected > 0) {
            logDao.logAction(staffUserId, "TREATMENT_UPDATED",
                    "Updated Appointment #" + appointmentId + " status to " + newStatus.trim().toUpperCase()
                            + " (Notes: " + treatmentNotes.trim() + ")");
            return true;
        }
        return false;
    }

    public boolean cancelAppointmentByUser(int appointmentId, int userId) {
        String sql = "UPDATE appointments SET status = 'CANCELLED' WHERE id = ? AND user_id = ? AND UPPER(status) = 'PENDING'";
        int rowsAffected = 0;

        try (Connection conn = ClinicdatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, appointmentId);
            pstmt.setInt(2, userId);
            rowsAffected = pstmt.executeUpdate();
        } catch (SQLException e) {
            System.err.println("Error cancelling appointment [" + e.getErrorCode() + "]: " + e.getMessage());
            return false;
        }

        if (rowsAffected > 0) {
            logDao.logAction(userId, "APPOINTMENT_CANCELLED",
                    "User ID " + userId + " cancelled pending Appointment #" + appointmentId);
            return true;
        }
        return false;
    }

    private Appointment mapRow(ResultSet rs) throws SQLException {
        return new Appointment(
                rs.getInt("id"),
                rs.getInt("user_id"),
                rs.getString("patient_name"),
                rs.getString("treatment_type"),
                rs.getString("symptoms"),
                rs.getString("appointment_date"),
                rs.getString("appointment_time"),
                rs.getString("status"),
                rs.getString("treatment_notes")
        );
    }
}