package com.refind.app.data.repository;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.google.firebase.firestore.FirebaseFirestore;
import com.refind.app.data.model.User;
import com.refind.app.util.Constants;
import com.refind.app.util.RepositoryCallback;

public class AuthRepository {

    private final FirebaseAuth auth = FirebaseAuth.getInstance();
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    public FirebaseUser getCurrentUser() {
        return auth.getCurrentUser();
    }

    public void register(String name, String email, String password, RepositoryCallback<User> callback) {
        auth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> {
                    FirebaseUser firebaseUser = result.getUser();
                    if (firebaseUser == null) {
                        callback.onError("Gagal membuat akun");
                        return;
                    }
                    UserProfileChangeRequest profile = new UserProfileChangeRequest.Builder()
                            .setDisplayName(name)
                            .build();
                    firebaseUser.updateProfile(profile);
                    User user = new User(firebaseUser.getUid(), name, email);
                    db.collection(Constants.COLLECTION_USERS).document(firebaseUser.getUid())
                            .set(user)
                            .addOnSuccessListener(unused -> callback.onSuccess(user))
                            .addOnFailureListener(e -> callback.onError(e.getMessage()));
                })
                .addOnFailureListener(e -> callback.onError(e.getMessage()));
    }

    public void login(String email, String password, RepositoryCallback<User> callback) {
        auth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> {
                    FirebaseUser firebaseUser = result.getUser();
                    if (firebaseUser == null) {
                        callback.onError("Login gagal");
                        return;
                    }
                    db.collection(Constants.COLLECTION_USERS).document(firebaseUser.getUid()).get()
                            .addOnSuccessListener(document -> {
                                User user = document.toObject(User.class);
                                if (user == null) {
                                    String displayName = firebaseUser.getDisplayName();
                                    user = new User(firebaseUser.getUid(),
                                            displayName != null ? displayName : firebaseUser.getEmail(),
                                            firebaseUser.getEmail());
                                    db.collection(Constants.COLLECTION_USERS).document(firebaseUser.getUid()).set(user);
                                }
                                callback.onSuccess(user);
                            })
                            .addOnFailureListener(e -> callback.onError(e.getMessage()));
                })
                .addOnFailureListener(e -> callback.onError(e.getMessage()));
    }

    public void fetchUser(String uid, RepositoryCallback<User> callback) {
        db.collection(Constants.COLLECTION_USERS).document(uid).get()
                .addOnSuccessListener(document -> callback.onSuccess(document.toObject(User.class)))
                .addOnFailureListener(e -> callback.onError(e.getMessage()));
    }

    public void logout() {
        auth.signOut();
    }
}
