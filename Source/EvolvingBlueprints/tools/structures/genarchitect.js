// AK Evolving Blueprints: the architect's office for AK Trade Expansion's village development (design.md 8章, R91).
//   node tools/structures/genarchitect.js
// Writes src/main/resources/data/ak_blueprints/structure/facility/<style>/architect.nbt, one per village type (plains, desert,
// savanna, snowy, taiga); the Nether and the End use the plains look (Trade Expansion falls back to it, its design N-12).
// Trade Expansion's conventions (its tools/structures/genfacility.js): the template faces north, the front is the z = 0 side,
// the door is at x = width / 2, layer y = 0 is the floor, and the facility sign (kind=other, built=true) is the core at
// (width / 2, 1, depth - 2) facing north. Every other block of the box is air (the site is checked to be free).
// Level 2 / 3 use this same template (Trade Expansion uses level 1 when a level has no template of its own).
// Based on AK Garden Breeding's tools/structures/genflorist.js.
const n = require('./nbt.js');
const fs = require('fs');
const path = require('path');

const OUT = path.resolve(__dirname, '..', '..', 'src', 'main', 'resources', 'data', 'ak_blueprints', 'structure', 'facility');
const DATA_VERSION = 5023;
const W = 9, D = 7;

const S = (v) => ({t: 8, v});
const I = (v) => ({t: 3, v});
const C = (o) => ({t: 10, v: o});
const L = (arr, et) => ({t: 9, et, v: arr});

// roof: the stem of <stem>_stairs / <stem>_slab
const STYLES = {
	plains: {found: 'minecraft:cobblestone', floor: 'minecraft:oak_planks', post: 'minecraft:stripped_oak_log', wall: 'minecraft:white_terracotta',
		roof: 'minecraft:spruce', roofBlock: 'minecraft:spruce_planks', door: 'minecraft:oak_door', fence: 'minecraft:oak_fence', path: 'minecraft:oak_planks'},
	desert: {found: 'minecraft:smooth_sandstone', floor: 'minecraft:cut_sandstone', post: 'minecraft:stripped_jungle_log', wall: 'minecraft:sandstone',
		roof: 'minecraft:smooth_sandstone', roofBlock: 'minecraft:smooth_sandstone', door: 'minecraft:jungle_door', fence: 'minecraft:jungle_fence',
		path: 'minecraft:cut_sandstone'},
	savanna: {found: 'minecraft:cobblestone', floor: 'minecraft:acacia_planks', post: 'minecraft:stripped_acacia_log', wall: 'minecraft:acacia_planks',
		roof: 'minecraft:acacia', roofBlock: 'minecraft:acacia_planks', door: 'minecraft:acacia_door', fence: 'minecraft:acacia_fence',
		path: 'minecraft:acacia_planks'},
	snowy: {found: 'minecraft:stone_bricks', floor: 'minecraft:spruce_planks', post: 'minecraft:stripped_spruce_log', wall: 'minecraft:light_gray_terracotta',
		roof: 'minecraft:spruce', roofBlock: 'minecraft:spruce_planks', door: 'minecraft:spruce_door', fence: 'minecraft:spruce_fence',
		path: 'minecraft:spruce_planks'},
	taiga: {found: 'minecraft:mossy_cobblestone', floor: 'minecraft:spruce_planks', post: 'minecraft:spruce_log', wall: 'minecraft:spruce_planks',
		roof: 'minecraft:dark_oak', roofBlock: 'minecraft:dark_oak_planks', door: 'minecraft:spruce_door', fence: 'minecraft:spruce_fence',
		path: 'minecraft:spruce_planks'},
};

function build(style, m) {
	const palette = [];
	const index = new Map();
	const state = (id, props) => {
		const key = id + JSON.stringify(props || {});
		if (!index.has(key)) {
			const entry = {id: S(id)};
			if (props) entry.properties = C(Object.fromEntries(Object.entries(props).map(([k, v]) => [k, S(String(v))])));
			index.set(key, palette.length);
			palette.push(C(entry));
		}
		return index.get(key);
	};
	const grid = new Map();
	const set = (x, y, z, s) => {
		if (x < 0 || x >= W || z < 0 || z >= D || y < 0) throw new Error(`${style}: ${x},${y},${z} outside`);
		grid.set(`${x},${y},${z}`, s);
	};
	const block = (id) => state(id);
	const log = (id) => /_log$|_wood$/.test(id) ? state(id, {axis: 'y'}) : block(id);
	const stairs = (facing) => state(m.roof + '_stairs', {facing, half: 'bottom', shape: 'straight', waterlogged: 'false'});
	const mid = Math.floor(W / 2);

	// Floor: a foundation ring and a wooden floor inside. The front row z = 0 is a porch with a path to the door.
	for (let x = 0; x < W; x++) for (let z = 0; z < D; z++) {
		const edge = x === 0 || x === W - 1 || z === 1 || z === D - 1;
		set(x, 0, z, z === 0 ? block(Math.abs(x - mid) <= 1 ? m.path : 'minecraft:grass_block') : edge ? block(m.found) : block(m.floor));
	}
	// Porch: fence posts with lanterns either side of the path, a sign board (a lectern) to the side.
	for (const x of [mid - 2, mid + 2]) {
		set(x, 1, 0, block(m.fence));
		set(x, 2, 0, state('minecraft:lantern', {hanging: 'false', waterlogged: 'false'}));
	}
	set(1, 1, 0, state('minecraft:potted_azure_bluet'));
	set(W - 2, 1, 0, state('minecraft:potted_cornflower'));

	// Walls (z = 1..D-1): corner posts, wide windows (the drawings need light), the door in the middle of the front.
	for (let y = 1; y <= 3; y++) {
		for (let x = 0; x < W; x++) for (let z = 1; z < D; z++) {
			const corner = (x === 0 || x === W - 1) && (z === 1 || z === D - 1);
			const wall = x === 0 || x === W - 1 || z === 1 || z === D - 1;
			if (!wall) continue;
			const window = y === 2 && !corner && ((z === 1 && (x === 1 || x === 2 || x === W - 2 || x === W - 3))
				|| ((x === 0 || x === W - 1) && (z === 3 || z === 4)) || (z === D - 1 && (x === 2 || x === W - 3)));
			if (corner) set(x, y, z, log(m.post));
			else if (window) set(x, y, z, block('minecraft:glass_pane'));
			else set(x, y, z, block(m.wall));
		}
	}
	set(mid, 1, 1, state(m.door, {facing: 'south', half: 'lower', hinge: 'left', open: 'false', powered: 'false'}));
	set(mid, 2, 1, state(m.door, {facing: 'south', half: 'upper', hinge: 'left', open: 'false', powered: 'false'}));
	set(mid, 3, 0, state('minecraft:white_wall_banner', {facing: 'north'}));

	// Gable roof along z (the gable faces the front): three steps of stairs and a ridge of slabs.
	for (let z = 1; z < D; z++) {
		for (let x = 0; x < W; x++) set(x, 4, z, x === 0 ? stairs('east') : x === W - 1 ? stairs('west') : block(m.roofBlock));
		for (let x = 1; x < W - 1; x++) set(x, 5, z, x === 1 ? stairs('east') : x === W - 2 ? stairs('west') : block(m.roofBlock));
		for (let x = 2; x < W - 2; x++) set(x, 6, z, x === 2 ? stairs('east') : x === W - 3 ? stairs('west') : block(m.roofBlock));
		set(mid, 7, z, state(m.roof + '_slab', {type: 'bottom', waterlogged: 'false'}));
	}

	// Inside: the core sign at the back, drafting desks and a cartography table along the sides, bookshelves at the back.
	set(mid, 1, D - 2, state('ak_trade_expansion:facility_sign', {facing: 'north', kind: 'other', built: 'true'}));
	set(1, 1, 2, state('ak_blueprints:drafting_desk', {facing: 'east'}));
	set(W - 2, 1, 2, state('ak_blueprints:drafting_desk', {facing: 'west'}));
	set(1, 1, 4, block('minecraft:cartography_table'));
	set(W - 2, 1, 4, state('minecraft:lectern', {facing: 'west', has_book: 'false', powered: 'false'}));
	for (const x of [1, 2, W - 3, W - 2]) {
		set(x, 1, D - 2, block('minecraft:bookshelf'));
		set(x, 2, D - 2, block(x === 1 || x === W - 2 ? 'minecraft:bookshelf' : 'minecraft:air'));
	}
	set(mid, 3, 3, state('minecraft:lantern', {hanging: 'true', waterlogged: 'false'}));

	// Air everywhere else in the box.
	let H = 0;
	for (const key of grid.keys()) H = Math.max(H, Number(key.split(',')[1]) + 1);
	const air = block('minecraft:air');
	for (let x = 0; x < W; x++) for (let y = 0; y < H; y++) for (let z = 0; z < D; z++) {
		if (!grid.has(`${x},${y},${z}`)) grid.set(`${x},${y},${z}`, air);
	}
	const blocks = [];
	for (const [key, s] of grid) blocks.push(C({pos: L(key.split(',').map(Number).map(I), 3), state: I(s)}));
	const root = C({
		size: L([I(W), I(H), I(D)], 3),
		entities: L([], 10),
		blocks: L(blocks, 10),
		palette: L(palette, 10),
		DataVersion: I(DATA_VERSION),
	});
	const file = path.join(OUT, style, 'architect.nbt');
	fs.mkdirSync(path.dirname(file), {recursive: true});
	fs.writeFileSync(file, n.write(root));
	const back = n.plain(n.read(fs.readFileSync(file)));
	console.log(style, 'architect', back.size, back.blocks.length, 'blocks', back.palette.length, 'states');
}

for (const [style, m] of Object.entries(STYLES)) build(style, m);
