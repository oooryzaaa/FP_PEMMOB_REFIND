package com.refind.app.ui.claim;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.google.firebase.auth.FirebaseAuth;
import com.refind.app.data.model.Claim;
import com.refind.app.data.model.Report;
import com.refind.app.data.repository.ClaimRepository;
import com.refind.app.data.repository.ReportRepository;
import com.refind.app.util.RepositoryCallback;

public class ClaimViewModel extends ViewModel {

    private final ClaimRepository claimRepository = new ClaimRepository();
    private final ReportRepository reportRepository = new ReportRepository();

    private final MutableLiveData<Report> report = new MutableLiveData<>();
    private final MutableLiveData<Boolean> claimCreated = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> approved = new MutableLiveData<>(false);
    private final MutableLiveData<String> error = new MutableLiveData<>();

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

    public void createClaim(Report report, String matchId, int attempts) {
        if (report == null) {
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
        claim.setAttempts(attempts);
        claim.setStatus(Claim.STATUS_PENDING);

        claimRepository.createClaim(claim, new RepositoryCallback<Claim>() {
            @Override
            public void onSuccess(Claim data) {
                currentClaim = data;
                claimCreated.postValue(true);
            }

            @Override
            public void onError(String message) {
                error.postValue(message);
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
