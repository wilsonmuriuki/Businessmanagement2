#!/bin/bash
# Daily PostgreSQL backup script
BACKUP_DIR="/backups"
TIMESTAMP=$(date +%Y%m%d_%H%M%S)
DB_NAME="duka_pos"
DB_USER="postgres"

mkdir -p $BACKUP_DIR
pg_dump -U $DB_USER $DB_NAME | gzip > "$BACKUP_DIR/${DB_NAME}_backup_$TIMESTAMP.sql.gz"
echo "Backup completed: ${DB_NAME}_backup_$TIMESTAMP.sql.gz"
