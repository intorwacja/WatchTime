ALTER TABLE media
    DROP CONSTRAINT uq_media_provider_external_id;

ALTER TABLE media
    ADD CONSTRAINT uq_media_provider_external_id_is_movie UNIQUE (external_show_id, provider, is_movie);
