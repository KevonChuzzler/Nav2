package com.navipark.app;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "securex.db";
    private static final int DATABASE_VERSION = 5;

    public static final double RATE_CAR_LDV   = 25.0;
    public static final double RATE_MOTORBIKE  = 15.0;
    public static final double RATE_VALET      = 100.0;
    public static final double VALET_DEPOSIT   = 100.0;
    public static final int    GRACE_MINUTES   = 10;
    public static final double PENALTY_RATE    = 10.0;

    public DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE users (id INTEGER PRIMARY KEY AUTOINCREMENT, email TEXT UNIQUE, password TEXT, phone TEXT, name TEXT, surname TEXT, city TEXT, profile_pic TEXT, has_unpaid_penalty INTEGER DEFAULT 0)");
        db.execSQL("CREATE TABLE cars (id INTEGER PRIMARY KEY AUTOINCREMENT, email TEXT, make TEXT, model TEXT, color TEXT, numberplate TEXT, year TEXT, vehicle_type TEXT, vehicle_class TEXT, photo_path TEXT)");
        db.execSQL("CREATE TABLE bays (id INTEGER PRIMARY KEY AUTOINCREMENT, location TEXT, name TEXT, occupancy INTEGER DEFAULT 0, max_occupancy INTEGER DEFAULT 1)");
        db.execSQL("CREATE TABLE bookings (id INTEGER PRIMARY KEY AUTOINCREMENT, email TEXT, location TEXT, bay TEXT, spot TEXT, vehicle_class TEXT, start_time_ms INTEGER, end_time_ms INTEGER, total_price REAL, status TEXT DEFAULT 'upcoming', checked_in INTEGER DEFAULT 0, penalty_start_ms INTEGER DEFAULT 0, penalty_paid INTEGER DEFAULT 0)");
        db.execSQL("CREATE TABLE valet_sessions (id INTEGER PRIMARY KEY AUTOINCREMENT, email TEXT, location TEXT, arrival_time_ms INTEGER, handover_done INTEGER DEFAULT 0, car_requested INTEGER DEFAULT 0, start_time_ms INTEGER DEFAULT 0, end_time_ms INTEGER DEFAULT 0, deposit_paid INTEGER DEFAULT 0, total_paid REAL DEFAULT 0)");
        db.execSQL("CREATE TABLE obstructions (id INTEGER PRIMARY KEY AUTOINCREMENT, email TEXT, location TEXT, reported_bay TEXT, new_bay TEXT, report_time_ms INTEGER)");
        seedLocations(db);
    }

    private void seedLocations(SQLiteDatabase db) {
        String[] locations = {"UMP", "Ilanga Mall", "Riverside Mall", "Mbombela Stadium", "The Capital Inn", "Protea Hotel", "Lin Acres"};
        String[] rows = {"A", "B", "C", "D", "E"};
        for (String loc : locations) {
            for (String row : rows) {
                for (int c = 1; c <= 5; c++) {
                    ContentValues cv = new ContentValues();
                    cv.put("location", loc);
                    cv.put("name", row + c);
                    cv.put("occupancy", 0);
                    cv.put("max_occupancy", 2);
                    db.insert("bays", null, cv);
                }
            }
        }
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS users");
        db.execSQL("DROP TABLE IF EXISTS bays");
        db.execSQL("DROP TABLE IF EXISTS cars");
        db.execSQL("DROP TABLE IF EXISTS bookings");
        db.execSQL("DROP TABLE IF EXISTS valet_sessions");
        db.execSQL("DROP TABLE IF EXISTS obstructions");
        onCreate(db);
    }

    public boolean registerUser(String email, String password) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put("email", email); v.put("password", password);
        return db.insert("users", null, v) != -1;
    }

    public boolean checkUser(String email, String password) {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor c = db.rawQuery("SELECT * FROM users WHERE email=? AND password=?", new String[]{email, password});
        boolean ok = c.getCount() > 0; c.close(); return ok;
    }

    public boolean checkUserExists(String email) {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor c = db.rawQuery("SELECT id FROM users WHERE email=?", new String[]{email});
        boolean ok = c.getCount() > 0; c.close(); return ok;
    }

    public boolean updateProfile(String email, String phone, String name, String surname, String city, String profilePic) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues v = new ContentValues();
        if (phone != null) v.put("phone", phone);
        if (name != null) v.put("name", name);
        if (surname != null) v.put("surname", surname);
        if (city != null) v.put("city", city);
        if (profilePic != null) v.put("profile_pic", profilePic);
        return db.update("users", v, "email=?", new String[]{email}) > 0;
    }

    public Cursor getUserDetails(String email) {
        return this.getReadableDatabase().rawQuery("SELECT * FROM users WHERE email=?", new String[]{email});
    }

    public boolean hasUnpaidPenalty(String email) {
        Cursor c = this.getReadableDatabase().rawQuery(
            "SELECT id FROM bookings WHERE email=? AND penalty_start_ms>0 AND penalty_paid=0", new String[]{email});
        boolean has = c.getCount() > 0; c.close(); return has;
    }

    public double getPendingPenaltyAmount(String email) {
        Cursor c = this.getReadableDatabase().rawQuery(
            "SELECT penalty_start_ms FROM bookings WHERE email=? AND penalty_start_ms>0 AND penalty_paid=0 LIMIT 1",
            new String[]{email});
        double amount = 0;
        if (c.moveToFirst()) {
            long penaltyStart = c.getLong(0);
            long elapsed = System.currentTimeMillis() - penaltyStart;
            long blocks = elapsed / (10 * 60000L);
            amount = (blocks + 1) * DatabaseHelper.PENALTY_RATE;
        }
        c.close(); return amount;
    }

    public void markPenaltyPaid(String email) {
        ContentValues v = new ContentValues(); v.put("penalty_paid", 1);
        this.getWritableDatabase().update("bookings", v, "email=? AND penalty_paid=0", new String[]{email});
    }

    public boolean addCar(String email, String make, String model, String color, String numberplate,
                          String year, String type, String vehicleClass, String photoPath) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put("email", email); v.put("make", make); v.put("model", model);
        v.put("color", color); v.put("numberplate", numberplate); v.put("year", year);
        v.put("vehicle_type", type); v.put("vehicle_class", vehicleClass);
        v.put("photo_path", photoPath != null ? photoPath : "");
        return db.insert("cars", null, v) != -1;
    }

    public Cursor getCars(String email) {
        return this.getReadableDatabase().rawQuery("SELECT * FROM cars WHERE email=?", new String[]{email});
    }

    public boolean deleteCar(int carId) {
        return this.getWritableDatabase().delete("cars", "id=?", new String[]{String.valueOf(carId)}) > 0;
    }

    public Cursor getAvailableBays(String location, boolean isMotorbike) {
        if (isMotorbike) {
            return this.getReadableDatabase().rawQuery(
                "SELECT * FROM bays WHERE location=? AND occupancy < max_occupancy ORDER BY name ASC",
                new String[]{location});
        } else {
            return this.getReadableDatabase().rawQuery(
                "SELECT * FROM bays WHERE location=? AND occupancy=0 ORDER BY name ASC",
                new String[]{location});
        }
    }

    public Cursor getAllBays(String location) {
        return this.getReadableDatabase().rawQuery(
            "SELECT * FROM bays WHERE location=? ORDER BY name ASC", new String[]{location});
    }

    public void setBayOccupancy(String location, String bayName, int occupancy) {
        ContentValues v = new ContentValues(); v.put("occupancy", occupancy);
        this.getWritableDatabase().update("bays", v, "location=? AND name=?", new String[]{location, bayName});
    }

    public String assignNearbyBay(String location, String blockedBay, boolean isMotorbike) {
        Cursor c;
        if (isMotorbike) {
            c = this.getReadableDatabase().rawQuery(
                "SELECT name FROM bays WHERE location=? AND name!=? AND occupancy<max_occupancy LIMIT 1",
                new String[]{location, blockedBay});
        } else {
            c = this.getReadableDatabase().rawQuery(
                "SELECT name FROM bays WHERE location=? AND name!=? AND occupancy=0 LIMIT 1",
                new String[]{location, blockedBay});
        }
        String newBay = null;
        if (c.moveToFirst()) newBay = c.getString(0);
        c.close(); return newBay;
    }

    public long addBooking(String email, String location, String bay, String spot,
                           String vehicleClass, long startMs, long endMs, double price) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put("email", email); v.put("location", location); v.put("bay", bay);
        v.put("spot", spot); v.put("vehicle_class", vehicleClass);
        v.put("start_time_ms", startMs); v.put("end_time_ms", endMs);
        v.put("total_price", price); v.put("status", "upcoming");
        return db.insert("bookings", null, v);
    }

    public void setBookingCheckedIn(int bookingId) {
        ContentValues v = new ContentValues(); v.put("checked_in", 1); v.put("status", "active");
        this.getWritableDatabase().update("bookings", v, "id=?", new String[]{String.valueOf(bookingId)});
    }

    public void startPenalty(int bookingId, long penaltyStartMs) {
        ContentValues v = new ContentValues(); v.put("penalty_start_ms", penaltyStartMs); v.put("status", "penalty");
        this.getWritableDatabase().update("bookings", v, "id=?", new String[]{String.valueOf(bookingId)});
    }

    public Cursor getActiveBookings(String email, long currentTimeMs) {
        return this.getReadableDatabase().rawQuery(
            "SELECT * FROM bookings WHERE email=? AND end_time_ms > ? ORDER BY end_time_ms ASC",
            new String[]{email, String.valueOf(currentTimeMs)});
    }

    public Cursor getPastBookings(String email) {
        return this.getReadableDatabase().rawQuery(
            "SELECT * FROM bookings WHERE email=? ORDER BY start_time_ms DESC", new String[]{email});
    }

    public Cursor getUpcomingBooking(String email) {
        return this.getReadableDatabase().rawQuery(
            "SELECT * FROM bookings WHERE email=? AND end_time_ms > ? AND status IN ('upcoming','active') ORDER BY start_time_ms ASC LIMIT 1",
            new String[]{email, String.valueOf(System.currentTimeMillis())});
    }

    public String reportObstruction(String email, String location, String blockedBay, boolean isMotorbike) {
        String newBay = assignNearbyBay(location, blockedBay, isMotorbike);
        if (newBay == null) return null;
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put("email", email); v.put("location", location);
        v.put("reported_bay", blockedBay); v.put("new_bay", newBay);
        v.put("report_time_ms", System.currentTimeMillis());
        db.insert("obstructions", null, v);
        db.execSQL("UPDATE bookings SET bay=?, spot=? WHERE email=? AND status='active'",
            new String[]{newBay, newBay, email});
        return newBay;
    }

    public long createValetSession(String email, String location, long arrivalMs) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put("email", email); v.put("location", location);
        v.put("arrival_time_ms", arrivalMs); v.put("deposit_paid", 1);
        return db.insert("valet_sessions", null, v);
    }

    public Cursor getActiveValetSession(String email) {
        return this.getReadableDatabase().rawQuery(
            "SELECT * FROM valet_sessions WHERE email=? AND car_requested=0 ORDER BY id DESC LIMIT 1",
            new String[]{email});
    }

    public void markValetHandover(int sessionId, long startMs) {
        ContentValues v = new ContentValues(); v.put("handover_done", 1); v.put("start_time_ms", startMs);
        this.getWritableDatabase().update("valet_sessions", v, "id=?", new String[]{String.valueOf(sessionId)});
    }

    public double requestCar(int sessionId) {
        Cursor c = this.getReadableDatabase().rawQuery(
            "SELECT start_time_ms FROM valet_sessions WHERE id=?", new String[]{String.valueOf(sessionId)});
        double balance = 0;
        if (c.moveToFirst()) {
            long startMs = c.getLong(0);
            double hours = (System.currentTimeMillis() - startMs) / 3600000.0;
            double total = hours * RATE_VALET;
            balance = Math.max(0, total - VALET_DEPOSIT);
        }
        c.close();
        ContentValues v = new ContentValues();
        v.put("car_requested", 1); v.put("end_time_ms", System.currentTimeMillis()); v.put("total_paid", balance);
        this.getWritableDatabase().update("valet_sessions", v, "id=?", new String[]{String.valueOf(sessionId)});
        return balance;
    }
}
