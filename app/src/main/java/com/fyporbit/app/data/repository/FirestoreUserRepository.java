package com.fyporbit.app.data.repository;

import com.fyporbit.app.core.Callback;
import com.fyporbit.app.data.model.ProfileException;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.data.model.UserFactory;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/** Firestore implementation of {@link UserRepository}. Collection: users/{uid}. */
public class FirestoreUserRepository implements UserRepository {

    static final String USERS = "users";

    private final FirebaseFirestore db;

    public FirestoreUserRepository(FirebaseFirestore db) {
        this.db = db;
    }

    @Override
    public void loadProfile(String uid, Callback<User> callback) {
        db.collection(USERS).document(uid).get()
                .addOnSuccessListener(snapshot -> {
                    try {
                        Map<String, Object> data = snapshot.exists() ? snapshot.getData() : null;
                        callback.onSuccess(UserFactory.fromMap(uid, data));
                    } catch (ProfileException e) {
                        callback.onError(FirebaseErrorMapper.map(e));
                    }
                })
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    @Override
    public void createStudentProfile(String uid, String name, String email, Callback<User> callback) {
        // Exactly the fields firestore.rules allows on create. The role is fixed to "student";
        // the rules reject any other role, so a modified app still cannot become committee.
        Map<String, Object> profile = new HashMap<>();
        profile.put("role", Role.STUDENT.getStoredValue());
        profile.put("name", name);
        profile.put("email", email);
        profile.put("skills", new ArrayList<String>());
        profile.put("active", true);
        profile.put("createdAt", FieldValue.serverTimestamp());

        db.collection(USERS).document(uid).set(profile)
                .addOnSuccessListener(unused -> loadProfile(uid, callback))
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    @Override
    public void updateExpertise(String uid, java.util.List<String> expertise, boolean available, Callback<User> callback) {
        Map<String, Object> update = new HashMap<>();
        update.put("expertise", expertise);
        update.put("available", available);
        db.collection(USERS).document(uid).update(update)
                .addOnSuccessListener(unused -> loadProfile(uid, callback))
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }
}
