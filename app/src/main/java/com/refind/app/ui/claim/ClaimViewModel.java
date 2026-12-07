package com.refind.app.ui.claim;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.google.firebase.auth.FirebaseAuth;
import com.refind.app.data.model.Claim;
import com.refind.app.data.model.Report;
import com.refind.app.data.repository.ClaimRepository;
import com.refind.app.data.repository.ReportRepository;
import com.refind.app.util.AnswerNormalizer;
import com.refind.app.util.RepositoryCallback;

public class ClaimViewModel extends ViewModel {

    public static final int MAX_ATTEMPTS = 3;

    private final ClaimRepository claimRepository = new ClaimRepository();
    private final ReportRepository reportRepository = new ReportRepository();

    private final MutableLiveData<Report> report = new MutableLiveData<>();
    private final MutableLiveData<Boolean> claimCreated = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> approved = new MutableLiveData<>(false);
    private final MutableLiveData<String> error = new MutableLiveData<>();
    /** Wrong answers so far. Survives rotation; still client-side only (see issue #21). */
    private final MutableLiveData<Integer> attempts = new MutableLiveData<>(0);
    private final MutableLiveData<Boolean> submitting = new MutableLiveData<>(false);

    private Claim currentClaim;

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
        if (used >= MAX_ATTEMPTS) {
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
}
