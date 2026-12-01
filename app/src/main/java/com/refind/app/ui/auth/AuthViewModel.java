package com.refind.app.ui.auth;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.google.firebase.auth.FirebaseUser;
import com.refind.app.data.model.User;
import com.refind.app.data.repository.AuthRepository;
import com.refind.app.util.RepositoryCallback;

public class AuthViewModel extends ViewModel {

    public static class State {
        public final boolean loading;
        public final boolean success;
        public final String error;

        public State(boolean loading, boolean success, String error) {
            this.loading = loading;
            this.success = success;
            this.error = error;
        }
    }

    private final AuthRepository repository = new AuthRepository();
    private final MutableLiveData<State> state = new MutableLiveData<>(new State(false, false, null));

    public LiveData<State> getState() {
        return state;
    }

    public FirebaseUser getCurrentUser() {
        return repository.getCurrentUser();
    }

    public void login(String email, String password) {
        state.setValue(new State(true, false, null));
        repository.login(email, password, new RepositoryCallback<User>() {
            @Override
            public void onSuccess(User data) {
                state.postValue(new State(false, true, null));
            }

            @Override
            public void onError(String message) {
                state.postValue(new State(false, false, message));
            }
        });
    }

    public void register(String name, String email, String password) {
        state.setValue(new State(true, false, null));
        repository.register(name, email, password, new RepositoryCallback<User>() {
            @Override
            public void onSuccess(User data) {
                state.postValue(new State(false, true, null));
            }

            @Override
            public void onError(String message) {
                state.postValue(new State(false, false, message));
            }
        });
    }
}
