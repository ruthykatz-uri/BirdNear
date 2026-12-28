package com.yourname.birdnear.data.remote;

import android.app.Activity;
import android.os.CancellationSignal;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialException;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.functions.FirebaseFunctions;
import com.yourname.birdnear.BuildConfig;

import java.util.function.Consumer;

/**
 * Who is using the app. Everybody starts as an anonymous user, which needs nothing from them. To post
 * sightings they sign in with Google.
 */
public final class Account {

    private Account() {
    }

    @Nullable
    public static FirebaseUser user() {
        return Cloud.isConfigured() ? FirebaseAuth.getInstance().getCurrentUser() : null;
    }

    public static boolean isSignedInWithGoogle() {
        FirebaseUser user = user();
        return user != null && !user.isAnonymous();
    }

    /** Signs in anonymously if nobody is signed in yet. */
    public static Task<Void> ensureSignedIn() {
        if (user() != null) {
            return Tasks.forResult(null);
        }
        return FirebaseAuth.getInstance().signInAnonymously().onSuccessTask(r -> Tasks.forResult(null));
    }

    /** Opens Google's sign-in sheet. {@code done} gets null on success, or what went wrong. */
    public static void signInWithGoogle(Activity activity, Consumer<Exception> done) {
        if (Cloud.isEmulator()) {
            // The emulator accepts a made-up Google account, so sign-in can be tried without one.
            finish("{\"sub\":\"test-user\",\"email\":\"tester@example.com\",\"name\":\"Tester\","
                    + "\"email_verified\":true}", done);
            return;
        }
        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(new GetSignInWithGoogleOption.Builder(
                        BuildConfig.GOOGLE_WEB_CLIENT_ID).build())
                .build();
        CredentialManager.create(activity).getCredentialAsync(activity, request,
                new CancellationSignal(), ContextCompat.getMainExecutor(activity),
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override
                    public void onResult(GetCredentialResponse response) {
                        Credential credential = response.getCredential();
                        if (credential instanceof CustomCredential
                                && credential.getType().equals(
                                GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL)) {
                            finish(GoogleIdTokenCredential.createFrom(credential.getData())
                                    .getIdToken(), done);
                        } else {
                            done.accept(new IllegalStateException("Not a Google account"));
                        }
                    }

                    @Override
                    public void onError(GetCredentialException problem) {
                        done.accept(problem);
                    }
                });
    }

    private static void finish(String token, Consumer<Exception> done) {
        FirebaseAuth auth = FirebaseAuth.getInstance();
        com.google.firebase.auth.AuthCredential google = GoogleAuthProvider.getCredential(token, null);
        FirebaseUser current = auth.getCurrentUser();
        // "Linking" keeps the anonymous user's id, so nothing they did is lost. If this Google
        // account already has an id of its own, sign in to that one.
        Task<AuthResult> task = current == null ? auth.signInWithCredential(google)
                : current.linkWithCredential(google)
                        .continueWithTask(link -> link.isSuccessful() ? link
                                : auth.signInWithCredential(google));
        task.addOnSuccessListener(result -> result.getUser().getIdToken(true)
                        .addOnCompleteListener(refreshed -> done.accept(null)))
                .addOnFailureListener(done::accept);
    }

    /** Deletes the account and everything it shared, then continues as an anonymous user. */
    public static Task<Void> delete() {
        return FirebaseFunctions.getInstance().getHttpsCallable("deleteAccount").call()
                .onSuccessTask(answer -> signOut());
    }

    /** Signs out, and continues as an anonymous user. */
    public static Task<Void> signOut() {
        FirebaseAuth.getInstance().signOut();
        return ensureSignedIn();
    }
}
