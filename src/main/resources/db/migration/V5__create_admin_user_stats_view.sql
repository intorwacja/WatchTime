CREATE VIEW admin_user_stats AS
SELECT u.id,
       u.subject,
       u.display_name,
       u.email,
       u.picture_url,
       u.role,
       u.blocked,
       u.created_at,
       MAX(w.watched_at)         AS last_watched_at,
       MAX(w.watched_at) IS NULL AS never_watched,
       COUNT(w.id)               AS watches,
       coalesce(SUM(CASE WHEN w.episode_id IS NULL
                             THEN m.runtime_minutes
                         ELSE e.runtime_minutes END), 0) AS minutes_watched
FROM users u
         LEFT JOIN watches w ON w.user_id = u.id
         LEFT JOIN media m ON m.id = w.media_id
         LEFT JOIN episodes e ON e.id = w.episode_id
GROUP BY u.id;