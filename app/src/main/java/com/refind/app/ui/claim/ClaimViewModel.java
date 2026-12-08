package com.refind.app.ui.claim;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.google.firebase.auth.FirebaseAuth;
import com.refind.app.data.model.Claim;
import com.refind.app.data.model.Report;
import com.refind.app.data.repository.ClaimRepository;
import com.refind.app.data.repository.ReportRepository;
import com.refind.app.util.AnswerNormalizer;
import com.refind.app.util.RepositoryCallback;

public class ClaimViewModel extends AndroidViewModel {

    public static final int MAX_ATTEMPTS = 3;
    private static final String PREFS = "claim_attempts";

    private final ClaimRepository claimRepository = new ClaimRepository();
    private final ReportRepository reportRepository = new ReportRepository();

    private final MutableLiveData<Report> report = new MutableLiveData<>();
    private final MutableLiveData<Boolean> claimCreated = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> approved = new MutableLiveData<>(false);
    private final MutableLiveData<String> error = new MutableLiveData<>();
    /**
     * Wrong answers so far for this claimant on this report. Persisted (Firestore
     * claimAttempts + a local copy) so leaving and reopening the screen does not reset it.
     */
    private final MutableLiveData<Integer> attempts = new MutableLiveData<>(0);
    /** False until the stored count is known; answering is blocked until then. */
    private final MutableLiveData<Boolean> attemptsLoaded = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> submitting = new MutableLiveData<>(false);

    private Claim currentClaim;
    private String loadedReportId;

    public ClaimViewModel(@NonNull Application application) {
        super(application);
    }

    public LiveData<Boolean> getAttemptsLoaded() {
        return attemptsLoaded;
    }

    public LiveData<Report> getReport() {
        return report;
    }

    public LiveData<Boolean> getClaimCreated() {
        return claimCreated;
    }

    public LiveData<Boolean> getApproved() {
        return approved;
    }

    public LiveData<String> getError() {
        return error;
    }

    public LiveData<Integer> getAttempts() {
        return attempts;
    }

    public LiveData<Boolean> getSubmitting() {
        return submitting;
    }

    public void loadReport(String reportId) {
        loadAttempts(reportId);
        reportRepository.getReport(reportId, new RepositoryCallback<Report>() {
            @Override
            public void onSuccess(Report data) {
                report.postValue(data);
            }

            @Override
            public void onError(String message) {
                error.postValue(message);
            }
        });
    }

    /**
     * Creates the claim with the claimant's answer. The client never sees the expected answer:
     * Firestore rules compare it with reports/{id}/private/verification and refuse a wrong one,
     * which is counted as a failed attempt.
     */
    public void submitClaim(Report report, String matchId, String rawAnswer) {
        if (report == null || Boolean.TRUE.equals(submitting.getValue())) {
            return;
        }
        int used = attempts.getValue() == null ? 0 : attempts.getValue();
        if (used >= MAX_ATTEMPTS || !Boolean.TRUE.equals(attemptsLoaded.getValue())) {
            return;
        }
        String ownerId = FirebaseAuth.getInstance().getCurrentUser() != null
                ? FirebaseAuth.getInstance().getCurrentUser().getUid()
                : null;

        Claim claim = new Claim();
        claim.setMatchId(matchId == null ? "" : matchId);
        claim.setReportId(report.getId());
        claim.setOwnerId(ownerId);
        claim.setFinderId(report.getReporterId());
        claim.setAttempts(used);
        claim.setAnswer(AnswerNormalizer.normalize(rawAnswer));
        claim.setStatus(Claim.STATUS_PENDING);

        submitting.setValue(true);
        claimRepository.createClaim(claim, new RepositoryCallback<Claim>() {
            @Override
            public void onSuccess(Claim data) {
                currentClaim = data;
                submitting.postValue(false);
                claimCreated.postValue(true);
            }

            @Override
            public void onError(String message) {
                if (ClaimRepository.ERROR_WRONG_ANSWER.equals(message)) {
                    saveFailedAttempt(report.getId(), ownerId, used + 1);
                    attempts.postValue(used + 1);
                } else {
                    error.postValue(message);
                }
                submitting.postValue(false);
            }
        });
    }

    public void approveAfterBiometric(String reportId) {
        if (currentClaim == null) {
            error.setValue("Klaim belum dibuat");
            return;
        }
        claimRepository.approveAfterOwnerVerification(currentClaim, reportId, new RepositoryCallback<Void>() {
            @Override
            public void onSuccess(Void data) {
                approved.postValue(true);
            }

            @Override
            public void onError(String message) {
                error.postValue(message);
            }
        });
    }

    private void loadAttempts(String reportId) {
        String uid = currentUid();
        if (reportId == null || uid == null || reportId.equals(loadedReportId)) {
            return;
        }
        loadedReportId = reportId;
        int local = prefs().getInt(ClaimRepository.attemptsDocId(reportId, uid), 0);
        claimRepository.getFailedAttempts(reportId, uid, new RepositoryCallback<Integer>() {
            @Override
            public void onSuccess(Integer remote) {
                int count = Math.max(local, remote == null ? 0 : remote);
                attempts.postValue(Math.min(count, MAX_ATTEMPTS));
                attemptsLoaded.postValue(true);
            }

            @Override
            public void onError(String message) {
                attempts.postValue(Math.min(local, MAX_ATTEMPTS));
                attemptsLoaded.postValue(true);
            }
        });
    }

    private void saveFailedAttempt(String reportId, String uid, int count) {
        if (reportId == null || uid == null) {
            return;
        }
        prefs().edit().putInt(ClaimRepository.attemptsDocId(reportId, uid), count).apply();
        claimRepository.recordFailedAttempt(reportId, uid, count);
    }

    private SharedPreferences prefs() {
        return getApplication().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Locally stored wrong-answer count, also read by Kandidat cocok to hide the claim. */
    public static int localFailedAttempts(Context context, String reportId, String uid) {
        if (reportId == null || uid == null) {
            return 0;
        }
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getInt(ClaimRepository.attemptsDocId(reportId, uid), 0);
    }

    private static String currentUid() {
        return FirebaseAuth.getInstance().getCurrentUser() != null
                ? FirebaseAuth.getInstance().getCurrentUser().getUid()
                : null;
    }
}
