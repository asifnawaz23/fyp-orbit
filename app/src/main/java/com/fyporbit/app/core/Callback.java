package com.fyporbit.app.core;

/** Async result delivered on the main thread by repositories. */
public interface Callback<T> {
    void onSuccess(T value);

    void onError(AppError error);
}
