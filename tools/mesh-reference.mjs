#!/usr/bin/env node
// Writes the reference mesh of the landscape: the generator of the mock, run with seed 21 and the dusk values.
// One polygon per line: group, fill, opacity, then the unrounded x and y of each point.
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs'
import { dirname, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'

const root = resolve(dirname(fileURLToPath(import.meta.url)), '..')
const out = resolve(root, 'app/src/test/resources/backdrop/mesh-seed21.txt')
const mock = readFileSync(resolve(root, 'docs/design/mock.html'), 'utf8')

const begin = mock.indexOf('// mesh:begin')
const end = mock.indexOf('// mesh:end')
if (begin < 0 || end < begin) throw new Error('the mock has no mesh:begin and mesh:end markers')
const source = mock.slice(begin, end)

const polyLine = /^function poly\(.*$/m
if (!polyLine.test(source)) throw new Error('the mock has no poly function')
const recording = 'function poly(parent,pts,fill,op){lines.push([parent.group,fill,op==null?1:op,...pts.flat()].join(" "))}'

// The generator makes one <g> for each cloud group and sets its class: that class names the group.
const groups = { cloud: 'cloud1', 'cloud c2': 'cloud2' }
const svg = { group: 'static', appendChild() {} }
const document = { createElementNS: () => ({ setAttribute(name, value) { if (name === 'class') this.group = groups[value] } }) }

const lines = []
new Function('document', 'NS', 'svg', 'lines', `${source.replace(polyLine, recording)}\nlowpoly(svg,dusk,21)`)(document, '', svg, lines)
if (lines.some(line => line.startsWith('undefined'))) throw new Error('a polygon has no group')

mkdirSync(dirname(out), { recursive: true })
writeFileSync(out, lines.join('\n') + '\n')
console.log(`${lines.length} polygons -> ${out}`)
