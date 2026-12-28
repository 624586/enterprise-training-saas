-- 删除限时活动表。
-- 执行会永久删除 saas_promotion.activity 中的历史记录；如需留存，请先备份。
DROP TABLE IF EXISTS saas_promotion.activity;
