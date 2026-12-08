package com.refind.app.ui.dashboard;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.google.firebase.firestore.ListenerRegistration;
import com.refind.app.data.model.MatchCandidate;
import com.refind.app.data.model.Report;
import com.refind.app.data.model.User;
import com.refind.app.data.repository.AuthRepository;
import com.refind.app.data.repository.MatchRepository;
import com.refind.app.data.repository.ReportRepository;
import com.refind.app.util.RepositoryCallback;

import java.util.ArrayList;
import java.util.List;

public class DashboardViewModel extends ViewModel {

    private final ReportRepository reportRepository = new ReportRepository();
    private final MatchRepository matchRepository = new MatchRepository();
    private final AuthRepository authRepository = new AuthRepository();

    /** Max reports shown in the dashboard "Laporan aktif" section. */
    public static final int ACTIVE_PREVIEW_LIMIT = 5;

    private final MutableLiveData<List<Report>> myReports = new MutableLiveData<>();
    private final MutableLiveData<Integer> activeCount = new MutableLiveData<>(0);
    private final MutableLiveData<Integer> matchCount = new MutableLiveData<>(0);
    private final MutableLiveData<String> userName = new MutableLiveData<>("");
    /** Newest open (NEW) match of the user, opened by "Lihat kandidat". */
    private final MutableLiveData<MatchCandidate> latestMatch = new MutableLiveData<>();

    public LiveData<MatchCandidate> getLatestMatch() {
        return latestMatch;
    }

    private ListenerRegistration reportRegistration;
    private ListenerRegistration matchRegistration;

    public LiveData<List<Report>> getMyReports() {
        return myReports;
    }

    /** Total ACTIVE + MATCHED reports of the user (not only the ones shown). */
    public LiveData<Integer> getActiveCount() {
        return activeCount;
    }

    public LiveData<Integer> getMatchCount() {
        return matchCount;
    }

    public LiveData<String> getUserName() {
        return userName;
    }

    public void start(String uid) {
        if (reportRegistration != null) {
            reportRegistration.remove();
        }
        reportRegistration = reportRepository.listenMyActiveReports(uid, new RepositoryCallback<List<Report>>() {
            @Override
            public void onSuccess(List<Report> data) {
                // Already newest first; show the latest few, count all of them.
                int shown = Math.min(ACTIVE_PREVIEW_LIMIT, data.size());
                myReports.postValue(new ArrayList<>(data.subList(0, shown)));
                activeCount.postValue(data.size());
            }

            @Override
            public void onError(String message) {
            }
        });

        if (matchRegistration != null) {
            matchRegistration.remove();
        }
        matchRegistration = matchRepository.listenMatchesForOwner(uid, new RepositoryCallback<List<MatchCandidate>>() {
            @Override
            public void onSuccess(List<MatchCandidate> data) {
                int count = 0;
                MatchCandidate newest = null;
                for (MatchCandidate match : data) {
                    if (MatchCandidate.STATUS_NEW.equals(match.getStatus())) {
                        count++;
                        if (newest == null) {
                            newest = match; // data is sorted newest first
                        }
                    }
                }
                latestMatch.postValue(newest);
                matchCount.postValue(count);
            }

            @Override
            public void onError(String message) {
            }
        });

        authRepository.fetchUser(uid, new RepositoryCallback<User>() {
            @Override
            public void onSuccess(User data) {
                if (data != null && data.getName() != null) {
                    userName.postValue(data.getName());
                }
            }

            @Override
            public void onError(String message) {
            }
        });
    }

    @Override
    protected void onCleared() {
        if (reportRegistration != null) {
            reportRegistration.remove();
        }
        if (matchRegistration != null) {
            matchRegistration.remove();
        }
    }
}
