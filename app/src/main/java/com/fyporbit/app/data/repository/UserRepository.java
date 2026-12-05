package com.fyporbit.app.data.repository;

import com.fyporbit.app.core.Callback;
import com.fyporbit.app.data.model.User;

/** Reads and creates role profiles stored at Firestore users/{uid}. */
public interface UserRepository {

    void loadProfile(String uid, Callback<User> callback);

    void createStudentProfile(String uid, String name, String email, Callback<User> callback);
}
