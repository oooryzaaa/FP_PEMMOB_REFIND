package com.refind.app.util;

public interface RepositoryCallback<T> {
    void onSuccess(T data);

    void onError(String message);
}
