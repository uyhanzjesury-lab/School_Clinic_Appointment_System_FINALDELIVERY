package com.scc.ui;

import com.scc.dao.AppointmentDao;
import com.scc.model.Appointment;
import com.scc.model.user;

import java.util.List;
import java.util.Scanner;

public class ClinicUserMenu {
    private final AppointmentDao appointmentDao;
    private final Scanner scanner;

    public ClinicUserMenu(Scanner scanner) {
        this.appointmentDao = new AppointmentDao();
        this.scanner = scanner;
    }

    public void display(user currentUser) {
        boolean isMedicalStaff = "NURSE".equalsIgnoreCase(currentUser.identity())
                || "CLINIC STAFF".equalsIgnoreCase(currentUser.identity())
                || "ADMIN".equalsIgnoreCase(currentUser.identity());

        boolean active = true;
        while (active) {
            System.out.println("\n=========================================");
            System.out.println("     SCHOOL CLINIC TREATMENT PORTAL      ");
            System.out.println("=========================================");
            System.out.println("Logged in as: " + currentUser.username() + " (" + currentUser.identity() + ")");
            System.out.println("1. Set Appointment for Treatment");
            System.out.println("2. View My Appointments");
            System.out.println("3. Cancel My Pending Appointment");
            if (isMedicalStaff) {
                System.out.println("4. [Clinic Staff] View All Clinic Appointments");
                System.out.println("5. [Clinic Staff] Update Status & Record Treatment");
                System.out.println("6. Logout");
                System.out.print("Choose an option (1-6): ");
            } else {
                System.out.println("4. Logout");
                System.out.print("Choose an option (1-4): ");
            }

            String choice = scanner.nextLine().trim();
            if (isMedicalStaff) {
                switch (choice) {
                    case "1" -> setTreatmentAppointment(currentUser);
                    case "2" -> displayAppointments(appointmentDao.getAppointmentsByUserId(currentUser.id()), "MY CLINIC APPOINTMENTS");
                    case "3" -> cancelMyAppointment(currentUser);
                    case "4" -> displayAppointments(appointmentDao.getAllAppointments(), "ALL CLINIC TREATMENT APPOINTMENTS");
                    case "5" -> processPatientTreatment(currentUser);
                    case "6" -> active = false;
                    default -> System.out.println("Invalid option. Please choose 1-6.");
                }
            } else {
                switch (choice) {
                    case "1" -> setTreatmentAppointment(currentUser);
                    case "2" -> displayAppointments(appointmentDao.getAppointmentsByUserId(currentUser.id()), "MY CLINIC APPOINTMENTS");
                    case "3" -> cancelMyAppointment(currentUser);
                    case "4" -> active = false;
                    default -> System.out.println("Invalid option. Please choose 1-4.");
                }
            }
        }
        System.out.println(currentUser.username() + " logged out.");
    }

    private void setTreatmentAppointment(user currentUser) {
        System.out.println("\n--- SET APPOINTMENT FOR TREATMENT ---");
        System.out.print("Enter Patient Full Name (or press Enter to use '" + currentUser.username() + "'): ");
        String patientName = scanner.nextLine().trim();
        if (patientName.isBlank()) {
            patientName = currentUser.username();
        }

        System.out.println("Select Treatment Type:");
        System.out.println("  [1] General Medical Consultation");
        System.out.println("  [2] First Aid / Injury & Wound Treatment");
        System.out.println("  [3] Fever, Cough & Flu Checkup");
        System.out.println("  [4] Other Treatment");
        System.out.print("Choose treatment type (1-4): ");
        String typeChoice = scanner.nextLine().trim();

        String treatmentType = switch (typeChoice) {
            case "1" -> "General Medical Consultation";
            case "2" -> "First Aid / Wound Treatment";
            case "3" -> "Fever / Flu Checkup";
            case "4" -> {
                System.out.print("Specify treatment needed: ");
                yield scanner.nextLine().trim();
            }
            default -> null;
        };

        if (treatmentType == null || treatmentType.isBlank()) {
            System.out.println("Invalid treatment selection. Booking cancelled.");
            return;
        }

        System.out.print("Describe symptoms or reason for visit: ");
        String symptoms = scanner.nextLine().trim();
        if (symptoms.isBlank()) {
            System.out.println("Symptoms/reason cannot be empty. Booking cancelled.");
            return;
        }

        System.out.print("Enter preferred Appointment Date (e.g., 2026-11-23): ");
        String date = scanner.nextLine().trim();
        System.out.print("Enter preferred Appointment Time (e.g., 09:30 AM): ");
        String time = scanner.nextLine().trim();

        if (date.isBlank() || time.isBlank()) {
            System.out.println("Date and time are required. Booking cancelled.");
            return;
        }

        if (appointmentDao.bookAppointment(currentUser.id(), patientName, treatmentType, symptoms, date, time)) {
            System.out.println("-> Appointment successfully scheduled! Status: PENDING clinic confirmation.");
        } else {
            System.out.println("-> Failed to schedule appointment.");
        }
    }

    private void cancelMyAppointment(user currentUser) {
        List<Appointment> mine = appointmentDao.getAppointmentsByUserId(currentUser.id());
        displayAppointments(mine, "MY CLINIC APPOINTMENTS");
        if (mine.isEmpty()) return;

        int appId = readIntInput("Enter Pending Appointment ID to cancel (0 to go back): ");
        if (appId == 0) return;

        if (appointmentDao.cancelAppointmentByUser(appId, currentUser.id())) {
            System.out.println("-> Appointment #" + appId + " has been cancelled.");
        } else {
            System.out.println("-> Could not cancel. Make sure the ID belongs to you and is still PENDING.");
        }
    }

    private void processPatientTreatment(user staffUser) {
        List<Appointment> all = appointmentDao.getAllAppointments();
        displayAppointments(all, "ALL CLINIC TREATMENT APPOINTMENTS");
        if (all.isEmpty()) return;

        int appId = readIntInput("Enter Appointment ID to update (0 to cancel): ");
        if (appId == 0) return;

        System.out.print("Enter new status (APPROVED, COMPLETED, CANCELLED): ");
        String status = scanner.nextLine().trim().toUpperCase();
        if (!status.equals("APPROVED") && !status.equals("COMPLETED") && !status.equals("CANCELLED")) {
            System.out.println("Invalid status.");
            return;
        }

        System.out.print("Enter treatment notes / medicine given: ");
        String notes = scanner.nextLine().trim();
        if (notes.isBlank()) {
            notes = "Processed by " + staffUser.username();
        }

        if (appointmentDao.updateAppointmentTreatment(appId, status, notes, staffUser.id())) {
            System.out.println("-> Appointment #" + appId + " updated successfully.");
        } else {
            System.out.println("-> Appointment ID not found.");
        }
    }

    public static void displayAppointments(List<Appointment> list, String title) {
        System.out.println("\n================ " + title + " ================");
        if (list == null || list.isEmpty()) {
            System.out.println("No appointments found.");
            return;
        }

        System.out.printf("%-4s | %-15s | %-22s | %-12s | %-10s | %-11s | %-22s%n",
                "ID", "Patient", "Treatment Type", "Date", "Time", "Status", "Treatment Notes");
        System.out.println("----------------------------------------------------------------------------------------------------------------");
        for (Appointment a : list) {
            System.out.printf("%-4d | %-15s | %-22s | %-12s | %-10s | %-11s | %-22s%n",
                    a.id(),
                    shorten(a.patientName(), 15),
                    shorten(a.treatmentType(), 22),
                    shorten(a.appointmentDate(), 12),
                    shorten(a.appointmentTime(), 10),
                    shorten(a.status(), 11),
                    shorten(a.treatmentNotes(), 22));
        }
    }

    private int readIntInput(String prompt) {
        while (true) {
            System.out.print(prompt);
            String input = scanner.nextLine().trim();
            try {
                return Integer.parseInt(input);
            } catch (NumberFormatException e) {
                System.out.println("Invalid numeric input. Please enter a valid number.");
            }
        }
    }

    private static String shorten(String value, int maxLength) {
        if (value == null) return "";
        return value.length() <= maxLength ? value : value.substring(0, maxLength - 3) + "...";
    }
}