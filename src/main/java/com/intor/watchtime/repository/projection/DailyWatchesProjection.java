package com.intor.watchtime.repository.projection;

import java.time.LocalDate;

public interface DailyWatchesProjection {

    LocalDate getDay();

    long getMovies();

    long getEpisodes();
}
