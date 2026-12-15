package com.example.myapplication.data;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.example.myapplication.R;
import com.example.myapplication.data.database.AppDatabase;
import com.example.myapplication.data.entity.AppNotification;
import com.example.myapplication.data.entity.Contract;
import com.example.myapplication.data.entity.Invoice;
import com.example.myapplication.data.entity.Room;
import com.example.myapplication.data.entity.User;
import com.example.myapplication.ui.owner.OwnerMainActivity;
import com.example.myapplication.ui.tenant.TenantMainActivity;
import com.example.myapplication.utils.SessionManager;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentChange;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.WriteBatch;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

public class FirestoreSyncManager {

    private static final String TAG = "FirestoreSyncManager";

    public static final String COLLECTION_USERS = "users";
    public static final String COLLECTION_ROOMS = "rooms";
    public static final String COLLECTION_CONTRACTS = "contracts";
    public static final String COLLECTION_INVOICES = "invoices";
    public static final String COLLECTION_NOTIFICATIONS = "notifications";

    public static final String NOTIF_CHANNEL_ID = "TENANT_NOTIFICATION_CHANNEL";
    public static final String NOTIF_CHANNEL_NAME = "Thông báo phòng trọ";

    public interface OnSyncChangeListener {
        void onDataChanged();
    }

    public interface OnUserFetchCallback {
        void onUserFetched(@Nullable User user);
    }

    private static volatile FirestoreSyncManager instance;
    private static final AtomicLong lastNotifId = new AtomicLong(0);

    private final FirebaseFirestore firestore;
    private final AppDatabase db;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private final List<OnSyncChangeListener> syncListeners = new CopyOnWriteArrayList<>();

    private ListenerRegistration usersListener;
    private ListenerRegistration roomsListener;
    private ListenerRegistration contractsListener;
    private ListenerRegistration invoicesListener;
    private ListenerRegistration notificationsListener;

    private boolean isListening = false;

    private FirestoreSyncManager(Context context) {
        firestore = FirebaseFirestore.getInstance();
        db = AppDatabase.getInstance(context);
    }

    public static FirestoreSyncManager getInstance(Context context) {
        if (instance == null) {
            synchronized (FirestoreSyncManager.class) {
                if (instance == null) {
                    instance = new FirestoreSyncManager(context.getApplicationContext());
                }
            }
        }
        return instance;
    }

    public void addOnSyncChangeListener(OnSyncChangeListener listener) {
        if (listener != null && !syncListeners.contains(listener)) {
            syncListeners.add(listener);
        }
    }

    public void removeOnSyncChangeListener(OnSyncChangeListener listener) {
        if (listener != null) {
            syncListeners.remove(listener);
        }
    }

    private void notifyDataChanged() {
        mainHandler.post(() -> {
            for (OnSyncChangeListener listener : syncListeners) {
                try {
                    listener.onDataChanged();
                } catch (Exception e) {
                    Log.e(TAG, "Error notifying sync listener", e);
                }
            }
        });
    }

    public synchronized void startRealtimeSync() {
        if (isListening) return;
        isListening = true;

        // 1. Listen to USERS collection
        usersListener = firestore.collection(COLLECTION_USERS)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        Log.e(TAG, "Users listener error", error);
                        return;
                    }
                    if (snapshots != null) {
                        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
                            boolean hasChanges = false;
                            for (DocumentChange dc : snapshots.getDocumentChanges()) {
                                User u = dc.getDocument().toObject(User.class);
                                if (u != null) {
                                    if (dc.getType() == DocumentChange.Type.ADDED ||
                                            dc.getType() == DocumentChange.Type.MODIFIED) {
                                        db.userDao().insert(u);
                                        hasChanges = true;
                                    } else if (dc.getType() == DocumentChange.Type.REMOVED) {
                                        db.userDao().deleteById(u.getId());
                                        hasChanges = true;
                                    }
                                }
                            }
                            if (hasChanges) {
                                notifyDataChanged();
                            }
                        });
                    }
                });

        // 2. Listen to ROOMS collection
        roomsListener = firestore.collection(COLLECTION_ROOMS)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        Log.e(TAG, "Rooms listener error", error);
                        return;
                    }
                    if (snapshots != null) {
                        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
                            boolean hasChanges = false;
                            for (DocumentChange dc : snapshots.getDocumentChanges()) {
                                Room r = dc.getDocument().toObject(Room.class);
                                if (r != null) {
                                    if (r.getMaxTenants() <= 0) r.setMaxTenants(4);
                                    if (dc.getType() == DocumentChange.Type.ADDED ||
                                            dc.getType() == DocumentChange.Type.MODIFIED) {
                                        db.roomDao().insert(r);
                                        hasChanges = true;
                                    } else if (dc.getType() == DocumentChange.Type.REMOVED) {
                                        db.roomDao().deleteById(r.getId());
                                        hasChanges = true;
                                    }
                                }
                            }
                            if (hasChanges) {
                                notifyDataChanged();
                            }
                        });
                    }
                });

        // 3. Listen to CONTRACTS collection
        contractsListener = firestore.collection(COLLECTION_CONTRACTS)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        Log.e(TAG, "Contracts listener error", error);
                        return;
                    }
                    if (snapshots != null) {
                        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
                            boolean hasChanges = false;
                            for (DocumentChange dc : snapshots.getDocumentChanges()) {
                                Contract c = dc.getDocument().toObject(Contract.class);
                                if (c != null) {
                                    if (dc.getType() == DocumentChange.Type.ADDED ||
                                            dc.getType() == DocumentChange.Type.MODIFIED) {
                                        db.contractDao().insert(c);
                                        hasChanges = true;
                                    } else if (dc.getType() == DocumentChange.Type.REMOVED) {
                                        db.contractDao().deleteById(c.getId());
                                        hasChanges = true;
                                    }
                                }
                            }
                            if (hasChanges) {
                                notifyDataChanged();
                            }
                        });
                    }
                });

        // 4. Listen to INVOICES collection
        invoicesListener = firestore.collection(COLLECTION_INVOICES)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        Log.e(TAG, "Invoices listener error", error);
                        return;
                    }
                    if (snapshots != null) {
                        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
                            boolean hasChanges = false;
                            for (DocumentChange dc : snapshots.getDocumentChanges()) {
                                Invoice inv = parseInvoiceSnapshot(dc.getDocument());
                                if (inv != null) {
                                    if (dc.getType() == DocumentChange.Type.ADDED ||
                                            dc.getType() == DocumentChange.Type.MODIFIED) {
                                        db.invoiceDao().insert(inv);
                                        hasChanges = true;
                                    } else if (dc.getType() == DocumentChange.Type.REMOVED) {
                                        db.invoiceDao().deleteById(inv.getId());
                                        hasChanges = true;
                                    }
                                }
                            }
                            if (hasChanges) {
                                notifyDataChanged();
                            }
                        });
                    }
                });

        Log.d(TAG, "Realtime listeners started for all collections.");
    }

    public synchronized void stopRealtimeSync() {
        if (!isListening) return;
        if (usersListener != null) {
            usersListener.remove();
            usersListener = null;
        }
        if (roomsListener != null) {
            roomsListener.remove();
            roomsListener = null;
        }
        if (contractsListener != null) {
            contractsListener.remove();
            contractsListener = null;
        }
        if (invoicesListener != null) {
            invoicesListener.remove();
            invoicesListener = null;
        }
        stopListeningNotifications();
        isListening = false;
        Log.d(TAG, "Realtime listeners stopped.");
    }

    // --- PUSH OPERATIONS ---

    public void syncUser(User user) {
        if (user == null || user.getId() <= 0) return;
        firestore.collection(COLLECTION_USERS)
                .document(String.valueOf(user.getId()))
                .set(user)
                .addOnSuccessListener(aVoid -> Log.d(TAG, "Synced user " + user.getId()))
                .addOnFailureListener(e -> Log.e(TAG, "Failed to sync user", e));
    }

    public void syncRoom(Room room) {
        if (room == null || room.getId() <= 0) return;
        firestore.collection(COLLECTION_ROOMS)
                .document(String.valueOf(room.getId()))
                .set(room)
                .addOnSuccessListener(aVoid -> Log.d(TAG, "Synced room " + room.getId()))
                .addOnFailureListener(e -> Log.e(TAG, "Failed to sync room", e));
    }

    public void deleteRoom(long roomId) {
        if (roomId <= 0) return;
        firestore.collection(COLLECTION_ROOMS)
                .document(String.valueOf(roomId))
                .delete()
                .addOnSuccessListener(aVoid -> Log.d(TAG, "Deleted room from cloud " + roomId))
                .addOnFailureListener(e -> Log.e(TAG, "Failed to delete room from cloud", e));
    }

    public void syncContract(Contract contract) {
        if (contract == null || contract.getId() <= 0) return;
        firestore.collection(COLLECTION_CONTRACTS)
                .document(String.valueOf(contract.getId()))
                .set(contract)
                .addOnSuccessListener(aVoid -> Log.d(TAG, "Synced contract " + contract.getId()))
                .addOnFailureListener(e -> Log.e(TAG, "Failed to sync contract", e));
    }

    public void deleteContract(long contractId) {
        if (contractId <= 0) return;
        firestore.collection(COLLECTION_CONTRACTS)
                .document(String.valueOf(contractId))
                .delete()
                .addOnSuccessListener(aVoid -> Log.d(TAG, "Deleted contract from cloud " + contractId))
                .addOnFailureListener(e -> Log.e(TAG, "Failed to delete contract from cloud", e));
    }

    @Nullable
    private Invoice parseInvoiceSnapshot(@Nullable DocumentSnapshot doc) {
        if (doc == null || !doc.exists()) return null;
        Invoice inv = doc.toObject(Invoice.class);
        if (inv != null) {
            Boolean paidFlag = doc.getBoolean("isPaid");
            if (paidFlag == null) {
                paidFlag = doc.getBoolean("paid");
            }
            if (paidFlag != null) {
                inv.setPaid(paidFlag);
            }
        }
        return inv;
    }

    public void syncInvoice(Invoice invoice) {
        if (invoice == null || invoice.getId() <= 0) return;
        firestore.collection(COLLECTION_INVOICES)
                .document(String.valueOf(invoice.getId()))
                .set(invoice, SetOptions.merge())
                .addOnSuccessListener(aVoid -> Log.d(TAG, "Synced invoice " + invoice.getId()))
                .addOnFailureListener(e -> Log.e(TAG, "Failed to sync invoice", e));
    }

    public void deleteInvoice(long invoiceId) {
        if (invoiceId <= 0) return;
        firestore.collection(COLLECTION_INVOICES)
                .document(String.valueOf(invoiceId))
                .delete()
                .addOnSuccessListener(aVoid -> Log.d(TAG, "Deleted invoice from cloud " + invoiceId))
                .addOnFailureListener(e -> Log.e(TAG, "Failed to delete invoice from cloud", e));
    }

    // --- REALTIME NOTIFICATIONS ---

    public void sendNotificationToTenant(long targetUserId, long roomId, String title, String message, String type) {
        if (targetUserId <= 0) return;
        long now = System.currentTimeMillis();
        long notifId = lastNotifId.updateAndGet(prev -> now > prev ? now : prev + 1);
        AppNotification notification = new AppNotification(
                notifId,
                targetUserId,
                roomId,
                title,
                message,
                type,
                now,
                false
        );
        firestore.collection(COLLECTION_NOTIFICATIONS)
                .document(String.valueOf(notifId))
                .set(notification)
                .addOnSuccessListener(aVoid -> Log.d(TAG, "Sent notification to user " + targetUserId + ": " + title))
                .addOnFailureListener(e -> Log.e(TAG, "Failed to send notification to user", e));
    }

    public void sendNotification(long targetUserId, long roomId, String title, String message, String type) {
        sendNotificationToTenant(targetUserId, roomId, title, message, type);
    }

    public synchronized void startListeningNotifications(long currentUserId, Context context) {
        if (currentUserId <= 0 || context == null) return;
        if (notificationsListener != null) {
            notificationsListener.remove();
            notificationsListener = null;
        }

        Context appContext = context.getApplicationContext();
        createNotificationChannel(appContext);

        notificationsListener = firestore.collection(COLLECTION_NOTIFICATIONS)
                .whereEqualTo("targetUserId", currentUserId)
                .whereEqualTo("isRead", false)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        Log.e(TAG, "Notifications listener error", error);
                        return;
                    }
                    if (snapshots != null) {
                        for (DocumentChange dc : snapshots.getDocumentChanges()) {
                            if (dc.getType() == DocumentChange.Type.ADDED) {
                                AppNotification notif = dc.getDocument().toObject(AppNotification.class);
                                if (notif != null && !notif.isRead()) {
                                    showSystemNotification(appContext, notif);
                                    dc.getDocument().getReference().update("isRead", true);
                                }
                            }
                        }
                    }
                });
        Log.d(TAG, "Notifications listener started for user " + currentUserId);
    }

    public synchronized void stopListeningNotifications() {
        if (notificationsListener != null) {
            notificationsListener.remove();
            notificationsListener = null;
            Log.d(TAG, "Notifications listener stopped.");
        }
    }

    private void createNotificationChannel(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    NOTIF_CHANNEL_ID,
                    NOTIF_CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
            );
            channel.setDescription("Thông báo hóa đơn, thanh toán và hợp đồng phòng trọ");
            channel.enableVibration(true);
            channel.enableLights(true);
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    private void showSystemNotification(Context context, AppNotification notif) {
        if (context == null || notif == null) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                Log.w(TAG, "POST_NOTIFICATIONS permission not granted, skipping notification display");
                return;
            }
        }

        SessionManager sessionManager = new SessionManager(context);
        boolean isOwner = "OWNER".equalsIgnoreCase(sessionManager.getRole());
        Class<?> targetActivity = isOwner ? OwnerMainActivity.class : TenantMainActivity.class;

        Intent intent = new Intent(context, targetActivity);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        intent.putExtra("NOTIFICATION_TYPE", notif.getType());
        intent.putExtra("NOTIFICATION_ROOM_ID", notif.getRoomId());

        int reqCode = (int) (notif.getId() % Integer.MAX_VALUE);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0)
        );

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, NOTIF_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_custom_launcher)
                .setContentTitle(notif.getTitle())
                .setContentText(notif.getMessage())
                .setStyle(new NotificationCompat.BigTextStyle().bigText(notif.getMessage()))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent);

        try {
            NotificationManagerCompat.from(context).notify(reqCode, builder.build());
        } catch (SecurityException e) {
            Log.e(TAG, "SecurityException showing notification", e);
        }
    }

    // --- CROSS-DEVICE USER FETCH ---

    public void fetchAndSaveUserByPhone(String phone, OnUserFetchCallback callback) {
        firestore.collection(COLLECTION_USERS)
                .whereEqualTo("phone", phone)
                .limit(1)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    if (!querySnapshot.isEmpty()) {
                        DocumentSnapshot doc = querySnapshot.getDocuments().get(0);
                        User remoteUser = doc.toObject(User.class);
                        if (remoteUser != null) {
                            AppDatabase.getDatabaseWriteExecutor().execute(() -> {
                                db.userDao().insert(remoteUser);
                                if (callback != null) {
                                    mainHandler.post(() -> callback.onUserFetched(remoteUser));
                                }
                            });
                            return;
                        }
                    }
                    if (callback != null) {
                        mainHandler.post(() -> callback.onUserFetched(null));
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error fetching user by phone from Firestore", e);
                    if (callback != null) {
                        mainHandler.post(() -> callback.onUserFetched(null));
                    }
                });
    }

    // --- CROSS-DEVICE BULK FETCH ON LOGIN ---

    public void fetchOwnerDataFromFirestore(long ownerId, @Nullable Runnable onComplete) {
        if (ownerId <= 0) {
            if (onComplete != null) onComplete.run();
            return;
        }

        Task<QuerySnapshot> taskUsers = firestore.collection(COLLECTION_USERS).get();
        Task<QuerySnapshot> taskRooms = firestore.collection(COLLECTION_ROOMS)
                .whereEqualTo("ownerId", ownerId).get();
        Task<QuerySnapshot> taskContracts = firestore.collection(COLLECTION_CONTRACTS)
                .whereEqualTo("ownerId", ownerId).get();
        Task<QuerySnapshot> taskInvoices = firestore.collection(COLLECTION_INVOICES)
                .whereEqualTo("ownerId", ownerId).get();

        Tasks.whenAllComplete(taskUsers, taskRooms, taskContracts, taskInvoices)
                .addOnCompleteListener(allTask -> {
                    AppDatabase.getDatabaseWriteExecutor().execute(() -> {
                        try {
                            if (taskUsers.isSuccessful() && taskUsers.getResult() != null) {
                                for (DocumentSnapshot doc : taskUsers.getResult().getDocuments()) {
                                    User u = doc.toObject(User.class);
                                    if (u != null) db.userDao().insert(u);
                                }
                            }
                            if (taskRooms.isSuccessful() && taskRooms.getResult() != null) {
                                for (DocumentSnapshot doc : taskRooms.getResult().getDocuments()) {
                                    Room r = doc.toObject(Room.class);
                                    if (r != null) {
                                        if (r.getMaxTenants() <= 0) r.setMaxTenants(4);
                                        db.roomDao().insert(r);
                                    }
                                }
                            }
                            if (taskContracts.isSuccessful() && taskContracts.getResult() != null) {
                                for (DocumentSnapshot doc : taskContracts.getResult().getDocuments()) {
                                    Contract c = doc.toObject(Contract.class);
                                    if (c != null) db.contractDao().insert(c);
                                }
                            }
                            if (taskInvoices.isSuccessful() && taskInvoices.getResult() != null) {
                                for (DocumentSnapshot doc : taskInvoices.getResult().getDocuments()) {
                                    Invoice inv = parseInvoiceSnapshot(doc);
                                    if (inv != null) db.invoiceDao().insert(inv);
                                }
                            }
                        } catch (Exception e) {
                            Log.e(TAG, "Error saving fetched owner data to Room DB", e);
                        } finally {
                            if (onComplete != null) {
                                mainHandler.post(onComplete);
                            }
                        }
                    });
                });
    }

    public void fetchTenantDataFromFirestore(User tenant, @Nullable Runnable onComplete) {
        if (tenant == null) {
            if (onComplete != null) onComplete.run();
            return;
        }

        Task<QuerySnapshot> taskUsers = firestore.collection(COLLECTION_USERS).get();
        Task<QuerySnapshot> taskRooms = firestore.collection(COLLECTION_ROOMS).get();

        Long roomId = tenant.getRoomId();
        if (roomId != null && roomId > 0) {
            Task<QuerySnapshot> taskContracts = firestore.collection(COLLECTION_CONTRACTS)
                    .whereEqualTo("roomId", roomId).get();
            Task<QuerySnapshot> taskInvoices = firestore.collection(COLLECTION_INVOICES)
                    .whereEqualTo("roomId", roomId).get();

            Tasks.whenAllComplete(taskUsers, taskRooms, taskContracts, taskInvoices)
                    .addOnCompleteListener(allTask -> {
                        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
                            try {
                                if (taskUsers.isSuccessful() && taskUsers.getResult() != null) {
                                    for (DocumentSnapshot doc : taskUsers.getResult().getDocuments()) {
                                        User u = doc.toObject(User.class);
                                        if (u != null) db.userDao().insert(u);
                                    }
                                }
                                if (taskRooms.isSuccessful() && taskRooms.getResult() != null) {
                                    for (DocumentSnapshot doc : taskRooms.getResult().getDocuments()) {
                                        Room r = doc.toObject(Room.class);
                                        if (r != null) {
                                            if (r.getMaxTenants() <= 0) r.setMaxTenants(4);
                                            db.roomDao().insert(r);
                                        }
                                    }
                                }
                                if (taskContracts.isSuccessful() && taskContracts.getResult() != null) {
                                    for (DocumentSnapshot doc : taskContracts.getResult().getDocuments()) {
                                        Contract c = doc.toObject(Contract.class);
                                        if (c != null) db.contractDao().insert(c);
                                    }
                                }
                                if (taskInvoices.isSuccessful() && taskInvoices.getResult() != null) {
                                    for (DocumentSnapshot doc : taskInvoices.getResult().getDocuments()) {
                                        Invoice inv = parseInvoiceSnapshot(doc);
                                        if (inv != null) db.invoiceDao().insert(inv);
                                    }
                                }
                            } catch (Exception e) {
                                Log.e(TAG, "Error saving tenant data to Room DB", e);
                            } finally {
                                if (onComplete != null) {
                                    mainHandler.post(onComplete);
                                }
                            }
                        });
                    });
        } else {
            Tasks.whenAllComplete(taskUsers, taskRooms)
                    .addOnCompleteListener(allTask -> {
                        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
                            try {
                                if (taskUsers.isSuccessful() && taskUsers.getResult() != null) {
                                    for (DocumentSnapshot doc : taskUsers.getResult().getDocuments()) {
                                        User u = doc.toObject(User.class);
                                        if (u != null) db.userDao().insert(u);
                                    }
                                }
                                if (taskRooms.isSuccessful() && taskRooms.getResult() != null) {
                                    for (DocumentSnapshot doc : taskRooms.getResult().getDocuments()) {
                                        Room r = doc.toObject(Room.class);
                                        if (r != null) {
                                            if (r.getMaxTenants() <= 0) r.setMaxTenants(4);
                                            db.roomDao().insert(r);
                                        }
                                    }
                                }
                            } catch (Exception e) {
                                Log.e(TAG, "Error saving rooms/users to Room DB", e);
                            } finally {
                                if (onComplete != null) {
                                    mainHandler.post(onComplete);
                                }
                            }
                        });
                    });
        }
    }

    // --- BULK SYNC ALL DATA (SEED / RESTORE) ---

    public void syncAllLocalDataToFirestore(@Nullable Runnable onComplete) {
        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            List<User> users = db.userDao().getAllUsers();
            List<Room> rooms = db.roomDao().getAllRooms();
            List<Contract> contracts = db.contractDao().getAllContracts();
            List<Invoice> invoices = db.invoiceDao().getAllInvoices();

            WriteBatch batch = firestore.batch();

            if (users != null) {
                for (User u : users) {
                    batch.set(firestore.collection(COLLECTION_USERS).document(String.valueOf(u.getId())), u);
                }
            }
            if (rooms != null) {
                for (Room r : rooms) {
                    batch.set(firestore.collection(COLLECTION_ROOMS).document(String.valueOf(r.getId())), r);
                }
            }
            if (contracts != null) {
                for (Contract c : contracts) {
                    batch.set(firestore.collection(COLLECTION_CONTRACTS).document(String.valueOf(c.getId())), c);
                }
            }
            if (invoices != null) {
                for (Invoice inv : invoices) {
                    batch.set(firestore.collection(COLLECTION_INVOICES).document(String.valueOf(inv.getId())), inv);
                }
            }

            batch.commit()
                    .addOnSuccessListener(aVoid -> {
                        Log.d(TAG, "All local data successfully synced to Firestore batch!");
                        if (onComplete != null) {
                            mainHandler.post(onComplete);
                        }
                    })
                    .addOnFailureListener(e -> {
                        Log.e(TAG, "Failed to commit batch to Firestore", e);
                        if (onComplete != null) {
                            mainHandler.post(onComplete);
                        }
                    });
        });
    }
}
