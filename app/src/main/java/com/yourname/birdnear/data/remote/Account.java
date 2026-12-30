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
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.auth.UserInfo;
import com.google.firebase.functions.FirebaseFunctions;
import com.yourname.birdnear.BuildConfig;

import java.util.List;
import java.util.function.Consumer;

/**
 * Who is using the app. Everybody starts as an anonymous user, which needs nothing from them, and may
 * share sightings. Signing in with Google adds their name, and lets them report posts.
 */
public final class Account {

    /** The anonymous sign-in that is under way, if there is one. */
    private static Task<Void> signingIn;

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

    /**
     * Signs in anonymously if nobody is signed in yet. Several parts of the app ask for this at the
     * same moment when it starts. They share one sign-in, or each would create a user of its own.
     */
    public static synchronized Task<Void> ensureSignedIn() {
        if (user() != null) {
            return Tasks.forResult(null);
        }
        if (signingIn == null || signingIn.isComplete()) {
            signingIn = FirebaseAuth.getInstance().signInAnonymously()
                    .onSuccessTask(r -> Tasks.forResult(null));
        }
        return signingIn;
    }

    /**
     * Opens Google's sign-in sheet.
     *
     * @param takenBack gets the ids of posts that have to be shared again, see {@link #finish}
     * @param done      gets null on success, or what went wrong
     */
    public static void signInWithGoogle(Activity activity, Consumer<List<String>> takenBack,
            Consumer<Exception> done) {
        askGoogle(activity, token -> finish(token, takenBack, done), done);
    }

    /** Lets the user choose a Google account, and hands over Google's proof of who they are. */
    private static void askGoogle(Activity activity, Consumer<String> token,
            Consumer<Exception> failed) {
        if (Cloud.isEmulator()) {
            // The emulator accepts a made-up Google account, so sign-in can be tried without one.
            token.accept("{\"sub\":\"test-user\",\"email\":\"tester@example.com\","
                    + "\"name\":\"Tester\",\"email_verified\":true}");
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
                            token.accept(GoogleIdTokenCredential.createFrom(credential.getData())
                                    .getIdToken());
                        } else {
                            failed.accept(new IllegalStateException("Not a Google account"));
                        }
                    }

                    @Override
                    public void onError(GetCredentialException problem) {
                        failed.accept(problem);
                    }
                });
    }

    /**
     * "Linking" keeps the anonymous user's id, so nothing they did is lost. If this Google account
     * already has an id of its own, we sign in to that one. Nobody could ever delete the posts of the
     * anonymous user again, so they are taken back first, and shared again by the new user.
     */
    private static void finish(String token, Consumer<List<String>> takenBack,
            Consumer<Exception> done) {
        FirebaseAuth auth = FirebaseAuth.getInstance();
        com.google.firebase.auth.AuthCredential google = GoogleAuthProvider.getCredential(token, null);
        FirebaseUser current = auth.getCurrentUser();
        Task<AuthResult> task = current == null ? auth.signInWithCredential(google)
                : current.linkWithCredential(google).continueWithTask(link ->
                        !(link.getException() instanceof FirebaseAuthUserCollisionException) ? link
                                : SharedSightings.deleteAllOf(current.getUid()).onSuccessTask(ids ->
                                        auth.signInWithCredential(google)
                                                .addOnCompleteListener(
                                                        result -> takenBack.accept(ids))));
        task.addOnSuccessListener(result -> result.getUser().getIdToken(true)
                        .addOnCompleteListener(refreshed -> done.accept(null)))
                .addOnFailureListener(done::accept);
    }

    /**
     * The user's name, or null. An account that began as an anonymous one has no name of its own,
     * only the one that Google gave.
     */
    @Nullable
    public static String name() {
        FirebaseUser user = user();
        if (user == null) {
            return null;
        }
        String name = user.getDisplayName();
        for (UserInfo info : user.getProviderData()) {
            if (name == null || name.isEmpty()) {
                name = info.getDisplayName();
            }
        }
        return name == null || name.isEmpty() ? null : name; // An anonymous user's name is empty.
    }

    /**
     * Deletes the account and everything it shared, then continues as a new anonymous user. For a
     * Google account Firebase wants a fresh sign-in first, so Google's sheet opens. If the user closes
     * it, or chooses another account, nothing is deleted.
     *
     * @param done gets null on success, or what went wrong
     */
    public static void delete(Activity activity, Consumer<Exception> done) {
        FirebaseUser user = user();
        if (user == null) {
            done.accept(new IllegalStateException("Nobody is signed in"));
            return;
        }
        if (Cloud.hasFunctions()) {
            report(FirebaseFunctions.getInstance().getHttpsCallable("deleteAccount").call()
                    .onSuccessTask(answer -> signOut()), done);
            return;
        }
        if (user.isAnonymous()) {
            report(SharedSightings.deleteAllOf(user.getUid())
                    // Firebase may refuse to delete an old anonymous user. It is empty by now, and
                    // nobody can use it any more.
                    .onSuccessTask(deleted -> user.delete().continueWithTask(any -> signOut())), done);
            return;
        }
        askGoogle(activity, token -> report(
                user.reauthenticate(GoogleAuthProvider.getCredential(token, null))
                        .onSuccessTask(same -> SharedSightings.deleteAllOf(user.getUid()))
                        // Last, so that if something above fails the user can try again.
                        .onSuccessTask(deleted -> user.delete())
                        .onSuccessTask(deleted -> signOut()), done), done);
    }

    private static void report(Task<Void> task, Consumer<Exception> done) {
        task.addOnSuccessListener(result -> done.accept(null)).addOnFailureListener(done::accept);
    }

    /** Signs out, and continues as an anonymous user. */
    public static Task<Void> signOut() {
        FirebaseAuth.getInstance().signOut();
        return ensureSignedIn();
    }
}
