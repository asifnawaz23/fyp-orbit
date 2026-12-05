package com.fyporbit.app.core;

import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.fyporbit.app.data.model.User;

/**
 * Holds the signed-in user for this process (Observer pattern via LiveData).
 * clear() wipes it on logout so the next account never sees the previous account's data.
 */
public class SessionManager {

    private final MutableLiveData<User> currentUser = new MutableLiveData<>(null);

    public LiveData<User> getCurrentUser() {
        return currentUser;
    }

    @Nullable
    public User peekUser() {
        return currentUser.getValue();
    }

    public void start(User user) {
        currentUser.setValue(user);
    }

    public void clear() {
        currentUser.setValue(null);
    }
}
