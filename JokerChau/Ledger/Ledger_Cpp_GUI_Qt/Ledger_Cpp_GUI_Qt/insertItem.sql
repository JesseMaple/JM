insert into items(
	item_name, item_type,
	generate_time, fade_time, in_repo_time, out_repo_time, in_repo,
	source, generator,
	cost, price, deal_price,
	mess, quality, preference,
	materials, physical_state, is_flammable, is_explosive, is_toxic, is_fragile
) values (
	?, ?,
	?, ?, ?, ?, ?,
	?, ?,
	?, ?, ?,
	?, ?, ?,
	?, ?, ?, ?, ?, ?
);