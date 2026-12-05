package com.fyporbit.app.core;

/** A live Firestore listener. ViewModels cancel it in onCleared() so no data leaks across accounts. */
public interface Subscription {
    void cancel();

    Subscription NONE = () -> { };
}
