package com.refind.app.ui.report;

import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.google.firebase.firestore.ListenerRegistration;
import com.refind.app.data.model.Report;
import com.refind.app.data.repository.ReportRepository;
import com.refind.app.util.RepositoryCallback;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ReportViewModel extends ViewModel {

    public static class SubmitState {
        public final boolean loading;
        public final Report report;
        public final String error;

        public SubmitState(boolean loading, Report report, String error) {
            this.loading = loading;
            this.report = report;
            this.error = error;
        }
    }

    private final ReportRepository repository = new ReportRepository();
    private final MutableLiveData<SubmitState> submitState =
            new MutableLiveData<>(new SubmitState(false, null, null));
    private final MutableLiveData<List<Report>> reports = new MutableLiveData<>();

    /** Search (Laporan tab): results of {@link #reports} filtered by {@link #query}, client side. */
    public static final long SEARCH_DEBOUNCE_MS = 300;
    private final MutableLiveData<List<Report>> visibleReports = new MutableLiveData<>();
    private final Handler searchHandler = new Handler(Looper.getMainLooper());
    private final Runnable applySearch = this::publishVisible;
    private String query = "";
    private String activeType;
    private List<Report> latestReports;

    private ListenerRegistration listRegistration;

    public LiveData<SubmitState> getSubmitState() {
        return submitState;
    }

    public LiveData<List<Report>> getReports() {
        return reports;
    }

    /** Filtered list for the Laporan tab (type filter from Firestore + search query on top). */
    public LiveData<List<Report>> getVisibleReports() {
        return visibleReports;
    }

    public String getQuery() {
        return query;
    }

    /** Selected type filter of the Laporan tab: null = all. */
    public String getActiveType() {
        return activeType;
    }

    /** Stores the query right away and refilters after {@link #SEARCH_DEBOUNCE_MS}. */
    public void setQuery(String text) {
        query = text == null ? "" : text;
        searchHandler.removeCallbacks(applySearch);
        searchHandler.postDelayed(applySearch, SEARCH_DEBOUNCE_MS);
    }

    /** Stores the query and refilters immediately (search key, clear button). */
    public void setQueryNow(String text) {
        query = text == null ? "" : text;
        searchHandler.removeCallbacks(applySearch);
        publishVisible();
    }

    /** Starts listening for active reports of the current type if nothing is listening yet. */
    public void ensureActiveReports() {
        if (listRegistration == null) {
            observeActiveReports(activeType);
        }
    }

    private void publishVisible() {
        visibleReports.setValue(filter(latestReports, query));
    }

    /**
     * Case-insensitive match on item name, category, color, description and location name.
     * Extra whitespace is ignored and every word of the query must match somewhere.
     */
    static List<Report> filter(List<Report> source, String rawQuery) {
        if (source == null) {
            return null;
        }
        String normalized = normalize(rawQuery);
        if (normalized.isEmpty()) {
            return source;
        }
        String[] terms = normalized.split(" ");
        List<Report> result = new ArrayList<>();
        for (Report report : source) {
            String haystack = normalize(join(report.getItemName(), report.getCategory(),
                    report.getColor(), report.getDescription(), report.getAddress()));
            boolean matches = true;
            for (String term : terms) {
                if (!haystack.contains(term)) {
                    matches = false;
                    break;
                }
            }
            if (matches) {
                result.add(report);
            }
        }
        return result;
    }

    static String normalize(String text) {
        if (text == null) {
            return "";
        }
        return text.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    private static String join(String... parts) {
        StringBuilder builder = new StringBuilder();
        for (String part : parts) {
            if (part != null && !part.isEmpty()) {
                builder.append(part).append(' ');
            }
        }
        return builder.toString();
    }

    /** One-shot read for prefilling a form; {@code null} when missing or on error. */
    public void loadReport(String reportId, java.util.function.Consumer<Report> onLoaded) {
        repository.getReport(reportId, new RepositoryCallback<Report>() {
            @Override
            public void onSuccess(Report data) {
                onLoaded.accept(data);
            }

            @Override
            public void onError(String message) {
                onLoaded.accept(null);
            }
        });
    }

    public void submitReport(Report report, Bitmap photo) {
        submitReport(report, photo, null);
    }

    /** {@code targetLostId}: lost report a found report answers directly (may be null). */
    public void submitReport(Report report, Bitmap photo, String targetLostId) {
        submitState.setValue(new SubmitState(true, null, null));
        repository.createReport(report, photo, targetLostId, new RepositoryCallback<Report>() {
            @Override
            public void onSuccess(Report data) {
                submitState.postValue(new SubmitState(false, data, null));
            }

            @Override
            public void onError(String message) {
                submitState.postValue(new SubmitState(false, null, message));
            }
        });
    }

    public void observeActiveReports(String type) {
        activeType = type;
        if (listRegistration != null) {
            listRegistration.remove();
        }
        listRegistration = repository.listenActiveReports(type, new RepositoryCallback<List<Report>>() {
            @Override
            public void onSuccess(List<Report> data) {
                reports.postValue(data);
                searchHandler.post(() -> {
                    latestReports = data;
                    publishVisible();
                });
            }

            @Override
            public void onError(String message) {
            }
        });
    }

    public void observeMyReports(String uid) {
        if (listRegistration != null) {
            listRegistration.remove();
        }
        listRegistration = repository.listenMyReports(uid, 0, new RepositoryCallback<List<Report>>() {
            @Override
            public void onSuccess(List<Report> data) {
                reports.postValue(data);
            }

            @Override
            public void onError(String message) {
            }
        });
    }

    @Override
    protected void onCleared() {
        searchHandler.removeCallbacksAndMessages(null);
        if (listRegistration != null) {
            listRegistration.remove();
        }
    }
}
