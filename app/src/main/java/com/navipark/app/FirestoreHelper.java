package com.navipark.app;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * All Firestore database operations for NaviPark.
 * Replaces the SQLite DatabaseHelper for cloud-backed data.
 */
public class FirestoreHelper {

    private static final FirebaseFirestore db = FirebaseFirestore.getInstance();

    // ── Collection names ─────────────────────────────────────────────────────
    public static final String COL_USERS      = "users";
    public static final String COL_VEHICLES   = "vehicles";
    public static final String COL_BAYS       = "bays";
    public static final String COL_BOOKINGS   = "bookings";
    public static final String COL_VALET      = "valet_sessions";
    public static final String COL_OBSTRUCT   = "obstructions";

    // ── Pricing constants ────────────────────────────────────────────────────
    public static final double RATE_CAR_LDV   = 25.0;
    public static final double RATE_MOTORBIKE  = 15.0;
    public static final double RATE_VALET      = 100.0;
    public static final double VALET_DEPOSIT   = 100.0;
    public static final int    GRACE_MINUTES   = 10;
    public static final double PENALTY_RATE    = 10.0;

    // ── Location data ────────────────────────────────────────────────────────
    public static final String[] LOCATION_NAMES = {
        "UMP", "Ilanga Mall", "Riverside Mall",
        "Mbombela Stadium", "The Capital Inn", "Protea Hotel", "Lin Acres"
    };
    public static final double[] LOCATION_LATS = {
        -25.4753, -25.4667, -25.4635, -25.4572, -25.4659, -25.4643, -25.4700
    };
    public static final double[] LOCATION_LNGS = {
        30.9694, 30.9833, 30.9797, 30.9728, 30.9853, 30.9861, 30.9700
    };
    public static final boolean[] IS_VALET_VENUE = {
        false, false, false, false, true, true, false
    };

    // ── User operations ──────────────────────────────────────────────────────

    public static Task<Void> saveUser(String uid, String email, String name,
                                       String surname, String phone, String city) {
        Map<String, Object> user = new HashMap<>();
        user.put("email", email);
        user.put("name", name);
        user.put("surname", surname);
        user.put("phone", phone);
        user.put("city", city);
        user.put("profilePic", "");
        user.put("hasUnpaidPenalty", false);
        user.put("createdAt", System.currentTimeMillis());
        return db.collection(COL_USERS).document(uid).set(user);
    }

    public static Task<DocumentSnapshot> getUser(String uid) {
        return db.collection(COL_USERS).document(uid).get();
    }

    public static Task<Void> updateUserProfile(String uid, Map<String, Object> updates) {
        return db.collection(COL_USERS).document(uid).update(updates);
    }

    // ── Vehicle operations ───────────────────────────────────────────────────

    public static Task<DocumentReference> addVehicle(String uid, String make, String model,
            String color, String plate, String year, String type,
            String vehicleClass, String photoUrl) {
        Map<String, Object> v = new HashMap<>();
        v.put("uid", uid);
        v.put("make", make);
        v.put("model", model);
        v.put("color", color);
        v.put("numberplate", plate);
        v.put("year", year);
        v.put("vehicleType", type);
        v.put("vehicleClass", vehicleClass);
        v.put("photoUrl", photoUrl != null ? photoUrl : "");
        v.put("createdAt", System.currentTimeMillis());
        return db.collection(COL_VEHICLES).add(v);
    }

    public static Task<QuerySnapshot> getVehicles(String uid) {
        return db.collection(COL_VEHICLES)
                .whereEqualTo("uid", uid)
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .get();
    }

    public static Task<Void> deleteVehicle(String vehicleId) {
        return db.collection(COL_VEHICLES).document(vehicleId).delete();
    }

    // ── Bay operations ───────────────────────────────────────────────────────

    public static Task<QuerySnapshot> getBays(String location) {
        return db.collection(COL_BAYS)
                .whereEqualTo("location", location)
                .orderBy("name", Query.Direction.ASCENDING)
                .get();
    }

    public static Task<Void> setBayOccupancy(String location, String bayName, int occupancy) {
        return db.collection(COL_BAYS)
                .whereEqualTo("location", location)
                .whereEqualTo("name", bayName)
                .get()
                .continueWithTask(task -> {
                    if (task.isSuccessful() && !task.getResult().isEmpty()) {
                        DocumentSnapshot doc = task.getResult().getDocuments().get(0);
                        return doc.getReference().update("occupancy", occupancy);
                    }
                    return null;
                });
    }

    /** Seeds all 7 locations with 25 bays each if they don't exist yet */
    public static void seedBaysIfNeeded() {
        String[] rows = {"A", "B", "C", "D", "E"};
        for (String location : LOCATION_NAMES) {
            db.collection(COL_BAYS)
                .whereEqualTo("location", location)
                .limit(1)
                .get()
                .addOnSuccessListener(snap -> {
                    if (snap.isEmpty()) {
                        WriteBatch batch = db.batch();
                        for (String row : rows) {
                            for (int c = 1; c <= 5; c++) {
                                DocumentReference ref = db.collection(COL_BAYS).document();
                                Map<String, Object> bay = new HashMap<>();
                                bay.put("location", location);
                                bay.put("name", row + c);
                                bay.put("occupancy", 0);
                                bay.put("maxOccupancy", 2);
                                batch.set(ref, bay);
                            }
                        }
                        batch.commit();
                    }
                });
        }
    }

    // ── Booking operations ───────────────────────────────────────────────────

    public static Task<DocumentReference> addBooking(String uid, String location, String bay,
            String vehicleClass, long startMs, long endMs, double price) {
        Map<String, Object> b = new HashMap<>();
        b.put("uid", uid);
        b.put("location", location);
        b.put("bay", bay);
        b.put("vehicleClass", vehicleClass);
        b.put("startTimeMs", startMs);
        b.put("endTimeMs", endMs);
        b.put("totalPrice", price);
        b.put("status", "upcoming");
        b.put("checkedIn", false);
        b.put("penaltyStartMs", 0L);
        b.put("penaltyPaid", false);
        b.put("createdAt", System.currentTimeMillis());
        return db.collection(COL_BOOKINGS).add(b);
    }

    public static Task<QuerySnapshot> getUpcomingBookings(String uid) {
        long now = System.currentTimeMillis();
        return db.collection(COL_BOOKINGS)
                .whereEqualTo("uid", uid)
                .whereGreaterThan("endTimeMs", now)
                .orderBy("endTimeMs", Query.Direction.ASCENDING)
                .limit(1)
                .get();
    }

    public static Task<QuerySnapshot> getPastBookings(String uid) {
        return db.collection(COL_BOOKINGS)
                .whereEqualTo("uid", uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .get();
    }

    public static Task<Void> checkInBooking(String bookingId) {
        Map<String, Object> updates = new HashMap<>();
        updates.put("checkedIn", true);
        updates.put("status", "active");
        return db.collection(COL_BOOKINGS).document(bookingId).update(updates);
    }

    public static Task<Void> startPenalty(String bookingId, long penaltyStartMs) {
        Map<String, Object> updates = new HashMap<>();
        updates.put("penaltyStartMs", penaltyStartMs);
        updates.put("status", "penalty");
        return db.collection(COL_BOOKINGS).document(bookingId).update(updates);
    }

    public static Task<QuerySnapshot> getUnpaidPenalties(String uid) {
        return db.collection(COL_BOOKINGS)
                .whereEqualTo("uid", uid)
                .whereEqualTo("penaltyPaid", false)
                .whereGreaterThan("penaltyStartMs", 0L)
                .get();
    }

    public static Task<Void> markPenaltyPaid(String uid) {
        return db.collection(COL_BOOKINGS)
                .whereEqualTo("uid", uid)
                .whereEqualTo("penaltyPaid", false)
                .get()
                .continueWithTask(task -> {
                    if (task.isSuccessful()) {
                        WriteBatch batch = db.batch();
                        for (DocumentSnapshot d : task.getResult().getDocuments()) {
                            batch.update(d.getReference(), "penaltyPaid", true);
                        }
                        return batch.commit();
                    }
                    return null;
                });
    }

    // ── Obstruction ──────────────────────────────────────────────────────────

    public static Task<QuerySnapshot> findNearbyBay(String location, String blockedBay,
                                                      boolean isMotorbike) {
        Query q = db.collection(COL_BAYS).whereEqualTo("location", location);
        if (isMotorbike) {
            q = q.whereLessThan("occupancy", 2);
        } else {
            q = q.whereEqualTo("occupancy", 0);
        }
        return q.limit(5).get();
    }

    public static Task<Void> reportObstruction(String uid, String location,
                                                String blockedBay, String newBay) {
        Map<String, Object> o = new HashMap<>();
        o.put("uid", uid);
        o.put("location", location);
        o.put("reportedBay", blockedBay);
        o.put("newBay", newBay);
        o.put("reportTimeMs", System.currentTimeMillis());
        o.put("resolved", false);
        return db.collection(COL_OBSTRUCT).add(o).continueWithTask(t -> null);
    }

    // ── Valet ────────────────────────────────────────────────────────────────

    public static Task<DocumentReference> createValetSession(String uid, String location,
                                                              long arrivalMs) {
        Map<String, Object> v = new HashMap<>();
        v.put("uid", uid);
        v.put("location", location);
        v.put("arrivalTimeMs", arrivalMs);
        v.put("handoverDone", false);
        v.put("carRequested", false);
        v.put("startTimeMs", 0L);
        v.put("endTimeMs", 0L);
        v.put("depositPaid", true);
        v.put("totalPaid", 0.0);
        v.put("createdAt", System.currentTimeMillis());
        return db.collection(COL_VALET).add(v);
    }

    public static Task<QuerySnapshot> getActiveValetSession(String uid) {
        return db.collection(COL_VALET)
                .whereEqualTo("uid", uid)
                .whereEqualTo("carRequested", false)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(1)
                .get();
    }

    public static FirebaseFirestore getDb() { return db; }
}
