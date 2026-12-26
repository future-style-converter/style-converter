package com.styleconverter.runtime.columns

import com.styleconverter.runtime.columns.MulticolBoxFlow.Box
import com.styleconverter.runtime.columns.MulticolBoxFlow.Columns
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/**
 * Wave 58 lane L4. Every row is a random page that Chrome 155 laid out; the
 * numbers are its `getClientRects()`. The same rows stand in
 * MulticolBoxFlowTests.swift.
 *
 * `width count gap height column-height rows|- row-gap fill | boxes | pieces of
 * each box, in tree order | container height`. A box is `(height [t|b|l|r]band
 * words children)`; a piece is `x,y,width,height`. The word
 * `cols:count:gap:column-height:row-gap:fill` makes the box a multicol container.
 */
class MulticolBoxFlowTest {

    private val chrome = """
        40 2 0 - 45 rows 5 balance | (10 t5 b5 l2 r3 whole) | 0,0,20,20 | 45
        20 1 0 - - - 0 auto | (20) (60 t15 b10) | 0,0,20,20; 0,20,20,85 | 105
        40 2 0 120 - - 0 auto | (50) (60 b5 clone) | 0,0,20,50; 0,50,20,65 | 120
        110 4 10 - 80 rows 0 auto | (auto (40 avoid)) | 0,0,20,40; 0,0,20,40 | 80
        20 1 10 105 - - 0 auto | (auto t5 clone (80)) | 0,0,20,85; 0,5,20,80 | 105
        60 3 0 - 75 rows 0 balance | (auto (50 whole)) | 0,0,20,50; 0,0,20,50 | 75
        80 4 0 - 60 rows 5 balance | (10 t5 b15 l2 r3 avoid whole) | 0,0,20,30 | 60
        50 2 10 - 25 rows 0 auto | (25 whole) (15 avoid) | 0,0,20,25; 30,0,20,15 | 25
        80 3 10 - 50 rows 0 auto | (20 t10 l2 r3 avoid) (15) | 0,0,20,30; 0,30,20,15 | 50
        20 1 10 95 - rows 0 auto | (auto l2 r3 avoid (40 whole)) | 0,0,20,40; 2,0,15,40 | 95
        80 3 10 40 - - 0 balance | (75 t5) (45 t10) | 0,0,20,40 30,0,20,40; 60,0,20,40 90,0,20,15 | 40
        20 1 0 65 - rows 5 balance | (5 (5)) (auto (15)) | 0,0,20,5; 0,0,20,5; 0,5,20,15; 0,5,20,15 | 65
        20 1 0 - 60 rows 5 balance | (75) (5 span) (40) | 0,0,20,60 0,65,20,15; 0,80,20,5; 0,85,20,40 | 125
        80 4 0 100 65 rows 5 auto | (80 t5 b5 l2 r3 clone) (60) | 0,0,20,65 20,0,20,35; 20,35,20,30 40,0,20,30 | 100
        110 4 10 - 75 rows 10 balance | (60 t10 b5 l2 r3) | 0,0,20,18.75 30,0,20,18.75 60,0,20,18.75 90,0,20,18.75 | 75
        20 1 0 20 80 rows 5 auto | (55 b5 l2 r3 avoid whole) (80 t5 b5 l2 r3 clone) | 0,0,20,60; 0,60,20,20 0,85,20,80 | 20
        80 4 0 65 - rows 0 auto | (auto t5 l2 r3 clone (15)) (25 t5 b5 whole clone) | 0,0,20,20; 2,5,15,15; 0,20,20,35 | 65
        40 2 0 - 35 rows 0 auto | (70) (30 span) (40) | 0,0,20,35 20,0,20,35; 0,35,40,30; 0,65,20,5 20,65,20,5 0,70,20,30 | 105
        110 4 10 35 - - 0 balance | (5 t5 b5) (55) (20) | 0,0,20,15; 0,15,20,7.5 30,0,20,22.5 60,0,20,22.5 90,0,20,2.5; 90,2.5,20,20 | 35
        80 4 0 - 35 rows 0 balance | (auto (10)) (55) | 0,0,20,10; 0,0,20,10; 0,10,20,6.25 20,0,20,16.25 40,0,20,16.25 60,0,20,16.25 | 35
        110 4 10 75 - rows 5 auto | (20 l2 r3) (35 t5 whole clone break) (80 t5 l2 r3) | 0,0,20,20; 30,0,20,40; 30,40,20,35 60,0,20,50 | 75
        40 2 0 50 - rows 0 balance | (auto (25)) (5) (80) | 0,0,20,25; 0,0,20,25; 0,25,20,5; 0,30,20,20 20,0,20,50 0,50,20,5 20,50,20,5 | 50
        110 4 10 - 45 rows 10 auto | (50) (15 span) (5) | 0,0,20,12.5 30,0,20,12.5 60,0,20,12.5 90,0,20,12.5; 0,12.5,110,15; 0,27.5,20,5 | 45
        50 2 10 45 - rows 10 auto | (10) (20 t15 b10 l2 r3 avoid) (80 t10 b10 clone) | 0,0,20,10; 30,0,20,45; 0,55,20,45 30,55,20,45 0,110,20,45 30,110,20,25 | 45
        50 2 10 110 - rows 10 balance | (auto (auto (25) (20)) (auto l2 r3 (10))) (40 whole break) | 0,0,20,55; 0,0,20,45; 0,0,20,25; 0,25,20,20; 0,45,20,10; 2,45,15,10; 30,0,20,40 | 110
        60 3 0 - 55 rows 5 balance | (20) (60 (85 (75) (75)) (20) (55)) (65) | 0,0,20,20; 0,20,20,35 20,0,20,25; 0,20,20,35 20,0,20,50; 0,20,20,35 20,0,20,40; 20,40,20,15 40,0,20,55 0,60,20,5; 20,50,20,5 40,0,20,15; 40,15,20,40 0,60,20,5 20,60,20,5 40,60,20,5; 20,25,20,30 40,0,20,35 | 115
        20 1 10 - 40 rows 5 balance | (auto (auto (10))) (25 span) (35) (30 span) (80) | 0,0,20,10; 0,0,20,10; 0,0,20,10; 0,10,20,25; 0,35,20,5 0,45,20,30; 0,90,20,30; 0,120,20,10 0,135,20,40 0,180,20,30 | 220
        60 3 0 - 60 rows 5 balance | (auto cols:2:2:-:5:balance (40) (auto (5) (10) (25))) | 0,0,20,13.34 20,0,20,13.34 40,0,20,13.31; 0,0,9,13.34 11,0,9,13.34 20,0,9,13.31; 20,13.31,9,0.03 31,0,9,13.34 40,0,9,13.31 51,0,9,13.31; 20,13.31,9,0.03 31,0,9,4.97; 31,4.97,9,8.38 40,0,9,1.63; 40,1.63,9,11.69 51,0,9,13.31 | 60
        20 1 0 - 70 rows 0 balance | (auto cols:2:2:-:5:balance (auto (50) (70)) (80)) | 0,0,20,70 0,70,20,30; 0,0,9,70 11,0,9,50; 0,0,9,50; 0,50,9,20 11,0,9,50; 11,50,9,20 0,70,9,30 11,70,9,30 | 140
        20 1 10 - 75 rows 0 balance | (auto cols:2:0:-:5:balance (50 (65) (75) (75)) (25)) | 0,0,20,75 0,75,20,32.5; 0,0,10,50; 0,0,10,65; 0,65,10,10 10,0,10,65; 10,65,10,10 0,75,10,32.5 10,75,10,32.5; 0,50,10,25 | 150
        110 4 10 120 - - 0 auto | (auto cols:3:0:-:5:balance (75) (30 (75) (70))) | 0,0,20,73.34; 0,0,6.66,73.34 6.67,0,6.66,1.66; 6.67,1.66,6.66,30; 6.67,1.66,6.66,71.69 13.33,0,6.66,3.31; 13.33,3.31,6.66,70 | 120
        20 1 10 115 - - 0 auto | (auto cols:3:2:-:10:balance (auto (65) (55)) (45)) (35) | 0,0,20,55; 0,0,5.33,55 7.33,0,5.33,55 14.67,0,5.33,10; 0,0,5.33,55 7.33,0,5.33,10; 7.33,10,5.33,45 14.67,0,5.33,10; 14.67,10,5.33,45; 0,55,20,35 | 115
        40 2 0 105 - - 0 auto | (auto cols:2:2:-:5:auto (5) (10)) (90 (80 (50) (50))) | 0,0,20,15; 0,0,9,5; 0,5,9,10; 0,15,20,90; 0,15,20,80; 0,15,20,50; 0,65,20,40 20,0,20,10 | 105
        40 2 0 65 - - 0 auto | (auto cols:2:2:-:5:auto (auto (70) (80)) (30) (45)) (5) | 0,0,20,65 20,0,20,65; 0,0,9,65 11,0,9,65 20,0,9,20; 0,0,9,65 11,0,9,5; 11,5,9,60 20,0,9,20; 20,20,9,30; 20,50,9,15 31,0,9,30; 40,0,20,5 | 65
        60 3 0 70 65 rows 5 auto | (auto cols:2:0:35:0:balance (65 (45) (30) (5)) (auto (5) (5)) (25)) (15) (60) | 0,0,20,65 20,0,20,35; 0,0,10,35 10,0,10,30; 0,0,10,35 10,0,10,10; 10,10,10,25 20,0,10,5; 20,5,10,5; 10,30,10,5 20,0,10,5; 10,30,10,5; 20,0,10,5; 20,5,10,10 30,0,10,15; 20,35,20,15; 20,50,20,15 40,0,20,45 | 70
        20 1 0 90 - rows 5 auto | (45) (auto cols:3:2:50:5:balance (45) (60)) (15) | 0,0,20,45; 0,45,20,45; 0,45,5.33,35 7.33,45,5.33,10; 7.33,55,5.33,25 14.67,45,5.33,35; 0,95,20,15 | 90
        50 2 10 100 - - 0 auto | (auto (65) (auto (45) (20)) (60)) (auto cols:2:2:45:5:auto (65) (35) (50)) | 0,0,20,100 30,0,20,90; 0,0,20,65; 0,65,20,35 30,0,20,30; 0,65,20,35 30,0,20,10; 30,10,20,20; 30,30,20,60; 30,90,20,10 60,0,20,85; 30,90,9,10 41,90,9,10 60,0,9,35 71,0,9,10; 71,10,9,25 60,40,9,10; 60,50,9,35 71,40,9,15 | 100
        80 4 0 55 - - 0 auto | (auto cols:3:2:40:5:auto (auto (20)) (80 (70) (10)) (auto (5))) | 0,0,20,40; 0,0,5.33,20; 0,0,5.33,20; 0,20,5.33,20 7.33,0,5.33,40 14.67,0,5.33,20; 0,20,5.33,20 7.33,0,5.33,40 14.67,0,5.33,10; 14.67,10,5.33,10; 14.67,20,5.33,5; 14.67,20,5.33,5 | 55
        80 4 0 120 - - 0 auto | (auto cols:2:0:30:5:auto (auto (45) (65))) | 0,0,20,65; 0,0,10,30 10,0,10,30 0,35,10,30 10,35,10,20; 0,0,10,30 10,0,10,15; 10,15,10,15 0,35,10,30 10,35,10,20 | 120
        80 4 0 60 - - 0 auto | (45) (auto rel (45 wp:50 abs:-20:-:-)) | 0,0,20,45; ; 0,25,10,35 20,0,10,10 | 60
        30 1 10 100 - - 0 balance | (45 rel (30) (75 w:50 abs:-100:-:-)) | 0,0,30,45; 0,0,30,30; 0,-100,50,75 | 100
        20 1 10 60 - - 0 auto | (10) (45 rel (75 w:10 abs:-40:-:0)) | 0,0,20,10; 0,10,20,45; 0,-30,10,75 | 60
        80 3 10 - - - 0 balance | (75) (auto rel (10 w:50 abs:10:-:-)) | 0,0,20,31.67 30,0,20,31.67 60,0,20,11.65; ; 60,21.65,50,10 | 31.67
        70 2 10 75 - - 0 balance | (50) (45 rel (40) (45 wp:100 abs:-:-:5)) | 0,0,30,50; 0,50,30,17.5 40,0,30,27.5; 0,50,30,17.5 40,0,30,22.5; 45,22.5,30,45 | 75
        60 3 0 100 - - 0 auto | (5 rel (50 wp:50 abs:-:-:- (100 whole) (60 whole))) (50) | 0,0,20,5; 0,0,10,50; 0,0,10,100; 20,0,10,60; 0,5,20,50 | 100
        20 1 10 100 - - 0 auto | (5) (40 rel (80 whole wp:50 abs:-:-:-) (5)) | 0,0,20,5; 0,5,20,40; 0,5,10,80; 0,5,20,5 | 100
        20 1 0 - - - 0 auto | (auto rel (30) (auto (50) (25 whole wp:50 abs:-:-:-))) | 0,0,20,80; 0,0,20,30; 0,30,20,50; 0,30,20,50; 0,80,10,25 | 105
        150 4 10 40 - - 0 balance | (20 rel (20 w:50 abs:-:-:10) (25) (20 wp:100 abs:70:-:-)) | 0,0,30,20; 10,0,50,20; 0,0,30,22.5 40,0,30,2.5; 120,2.5,30,20 | 40
        70 2 10 60 - - 0 auto | (auto float wp:100 (10) (5 whole)) | 0,0,30,15; 0,0,30,10; 0,10,30,5 | 60
        80 4 0 75 - - 0 auto | (auto float wp:100 (30 whole) (50)) | 0,0,20,75 20,0,20,5; 0,0,20,30; 0,30,20,45 20,0,20,5 | 75
        20 1 0 75 - - 0 auto | (25 b5 (120 whole)) (40) | 0,0,20,30; 0,0,20,120; 0,30,20,40 | 75
        90 3 0 40 - - 0 auto | (100) (50 whole) (10) | 0,0,30,40 30,0,30,40 60,0,30,20; 90,0,30,50; 120,0,30,10 | 40
        110 4 10 100 - - 0 auto | (20 t5 (80 whole (75)) (10)) (60) | 0,0,20,25; 0,5,20,80; 0,5,20,75; 0,85,20,10; 0,25,20,60 | 100
        150 4 10 - - - 0 auto | (75) (40 (50) (10 t5)) | 0,0,30,75; 0,75,30,40; 0,75,30,50; 0,125,30,15 | 140
        120 4 0 100 - - 0 auto | (50 (20) (40 whole)) | 0,0,30,50; 0,0,30,20; 0,20,30,40 | 100
        120 4 0 75 - - 0 auto | (80 (50) (60 avoid)) (10) | 0,0,30,75 30,0,30,5; 0,0,30,50; 30,0,30,60; 30,5,30,10 | 75
        150 4 10 - - - 0 auto | (25 (130) (130 whole) (100 b5)) (130) | 0,0,30,25; 0,0,30,130; 0,130,30,130; 0,260,30,105; 0,25,30,130 | 365
        90 3 0 60 - - 0 auto | (30) (auto rel (25 whole w:50 abs:30:-:-)) (100) | 0,0,30,30; ; 30,0,50,25; 0,30,30,30 30,0,30,60 60,0,30,10 | 60
        110 3 10 40 - - 0 auto | (80) (auto rel (130 whole w:20 abs:0:-:-)) (60) | 0,0,30,40 40,0,30,40; ; 80,0,20,130; 80,0,30,40 120,0,30,20 | 40
        80 4 0 60 - - 0 balance | (auto (80 whole) (25)) | 0,0,20,80 20,0,20,25; 0,0,20,80; 20,0,20,25 | 60
        110 4 10 100 - - 0 auto | (80) (auto (120 whole (40)) (80)) (50) | 0,0,20,80; 30,0,20,120 60,0,20,80; 30,0,20,120; 30,0,20,40; 60,0,20,80; 60,80,20,20 90,0,20,30 | 100
        30 1 10 60 - - 0 balance | (45) (auto b5 (80 whole) (40)) (25) | 0,0,30,45; 40,0,30,80 80,0,30,45; 40,0,30,80; 80,0,30,40; 80,45,30,15 120,0,30,10 | 60
        110 3 10 60 - - 0 auto | (auto float wp:100 (100 whole) (75 b5) (45 whole)) | 0,0,30,100 40,0,30,60 80,0,30,60 120,0,30,45; 0,0,30,100; 40,0,30,60 80,0,30,20; 120,0,30,45 | 60
        20 1 0 60 - - 0 auto | (5) (45 rel (auto wp:50 abs:30:-:- (50 whole))) | 0,0,20,5; 0,5,20,45; 0,35,10,50; 0,35,10,50 | 60
        20 1 0 75 - - 0 auto | (10 rel (auto w:20 abs:70:-:- (30 whole))) | 0,0,20,10; 0,70,20,30; 0,70,20,30 | 75
        30 1 10 40 - - 0 auto | (30) (10 (130 whole)) (75) | 0,0,30,30; 0,30,30,10; 0,30,30,130; 40,0,30,40 80,0,30,35 | 40
        120 4 0 40 - - 0 auto | (auto rel (auto avoid w:10 abs:0:-:- (75 avoid))) | ; 0,0,10,40 30,0,10,35; 0,0,10,40 30,0,10,35 | 40
        60 2 0 100 - - 0 auto | (auto rel (auto wp:50 abs:70:-:- (130 avoid))) | ; 0,70,15,30 30,0,15,100; 0,70,15,30 30,0,15,100 | 100
        100 2 0 100 - - 0 auto | (100 t15 b15 clone (155)) | 0,0,50,100 50,0,50,60; 0,15,50,70 50,15,50,85 | 100
        60 2 0 60 - - 0 auto | (auto rel (80 whole) (50 wp:100 abs:-:-:-)) | 0,0,30,80; 0,0,30,80; 30,20,30,40 60,0,30,10 | 60
        60 2 0 60 - - 0 auto | (130 rel (100 wp:50 abs:-:10:-) (100 whole)) (30) | 0,0,30,100 30,0,30,30; 0,20,15,40 30,0,15,60; 0,0,30,100; 30,30,30,30 | 60
        120 4 0 75 - - 0 auto | (auto t10 (auto t10 (120 whole))) | 0,0,30,75 30,0,30,120; 0,10,30,65 30,0,30,120; 30,0,30,120 | 75
        120 4 0 75 - - 0 auto | (auto t10 (auto t10 (120 whole) (60))) | 0,0,30,75 30,0,30,120 60,0,30,60; 0,10,30,65 30,0,30,120 60,0,30,60; 30,0,30,120; 60,0,30,60 | 75
        20 1 10 40 - - 0 auto | (45 whole) (50 (20 break)) | 0,0,20,45; 30,0,20,40 60,0,20,10; 30,0,20,20 | 40
        80 3 10 100 - - 0 auto | (25) (10 rel (45 wp:100 abs:-:-:-) (10 break)) (30) | 0,0,20,25; 30,0,20,10; 30,0,20,45; 30,0,20,10; 30,10,20,30 | 100
        50 2 10 60 - - 0 auto | (30) (5 rel (auto break) (20 avoid wp:100 abs:-:-:-)) | 0,0,20,30; 30,0,20,5; ; 30,0,20,20 | 60
        20 1 10 60 - - 0 auto | (auto) (80 break) (40) | ; 30,0,20,60 60,0,20,20; 60,20,20,40 | 60
        20 1 0 100 - - 0 auto | (25) (100 (25 break)) (80) | 0,0,20,25; 20,0,20,100; 20,0,20,25; 40,0,20,80 | 100
        40 2 0 40 - - 0 auto | (35) (auto (40 t5 (100))) | 0,0,20,35; 20,0,20,40 40,0,20,5; 20,0,20,40 40,0,20,5; 20,5,20,35 40,0,20,40 60,0,20,25 | 40
        40 2 0 40 - - 0 auto | (75) (75 (40 t5 (100) (10 b5) (45)) (auto (45))) (5) | 0,0,20,40 20,0,20,35; 40,0,20,40 60,0,20,35; 40,0,20,40 60,0,20,5; 40,5,20,35 60,0,20,40 80,0,20,25; 80,25,20,15; 100,0,20,40 120,0,20,5; 60,5,20,35 80,0,20,10; 60,5,20,35 80,0,20,10; 60,35,20,5 | 40
        60 3 0 40 - - 0 auto | (30) (auto t10 (auto) (30)) | 0,0,20,30; 0,30,20,10 20,0,20,30; ; 20,0,20,30 | 40
        150 4 10 75 - - 0 balance | (5) (30 t10) | 0,0,30,5; 0,5,30,12.5 40,0,30,17.5 80,0,30,10 | 75
        120 4 0 100 - - 0 balance | (80) (40 t10 b10) (30 t5 whole) | 0,0,30,51.25 30,0,30,28.75; 30,28.75,30,22.5 60,0,30,37.5; 90,0,30,35 | 100
        30 1 10 - - - 0 balance | (100) (auto) (80 t10 b5 break) (75) | 0,0,30,100; ; 40,0,30,95; 40,95,30,75 | 170
        80 4 0 50 - - 0 balance | (110) (auto break) | 0,0,20,36.67 20,0,20,36.67 40,0,20,36.66;  | 50
        90 3 0 40 - - 0 auto | (45 float wp:100 (5 break)) | 0,0,30,40 30,0,30,5; 0,0,30,5 | 40
        120 4 0 100 - - 0 auto | (50 float wp:100 (80 t5 break)) | 0,0,30,50; 0,0,30,85 | 100
        120 4 0 - - - 0 balance | (30 float wp:100 (130 break)) (30) | 0,0,30,30; 0,0,30,32.5 30,0,30,32.5 60,0,30,32.5 90,0,30,32.5; 0,0,30,30 | 32.5
        90 3 0 40 - - 0 auto | (10) (45 float break wp:100 (20 (5))) | 0,0,30,10; 0,10,30,30 30,0,30,15; 0,10,30,20; 0,10,30,5 | 40
        90 3 0 40 - - 0 auto | (10) (30 rel (15) (25 wp:50 abs:5:-:- (5 (5 break)) (5 break))) | 0,0,30,10; 0,10,30,30; 0,10,30,15; 0,15,15,25; 0,15,15,5; 0,15,15,5; 30,0,15,5 | 40
        60 3 0 75 - - 0 auto | (120 (60 whole) (auto rel (45 whole wp:50 abs:10:10:-)) (120 whole)) (45 b10 avoid float wp:100) | 0,0,20,75 20,0,20,45; 0,0,20,60; ; 0,70,10,45; 20,0,20,120; 40,0,20,55 | 75
        20 1 0 40 - - 0 auto | (auto t5 (5) (80 rel (60 b10 whole wp:100 abs:0:-:-))) | 0,0,20,40 20,0,20,40 40,0,20,10; 0,5,20,5; 0,10,20,30 20,0,20,40 40,0,20,10; 0,10,20,70 | 40
    """.trimIndent().lines()

    /** Reads `(height words (child) ...)`; ids count in tree order from 1. */
    private class Reader(text: String) {
        private val tokens = text.replace("(", " ( ").replace(")", " ) ").trim().split(Regex(" +"))
        private var at = 0
        private var ids = 0

        fun boxes(): List<Box> {
            val out = ArrayList<Box>()
            while (at < tokens.size && tokens[at] == "(") {
                at++
                var box = Box(id = (++ids).toString(), height = tokens[at++].toDoubleOrNull())
                while (tokens[at] != ")") {
                    if (tokens[at] == "(") { box = box.copy(children = boxes()); continue }
                    val word = tokens[at++]
                    if (word.startsWith("cols:")) {
                        val v = word.split(":")
                        box = box.copy(columns = MulticolBoxFlow.Inner(v[1].toInt(), v[2].toDouble(),
                            v[3].toDoubleOrNull(), v[4].toDouble(), v[5] == "auto"))
                        continue
                    }
                    if (word.startsWith("w") && word[1] in ":p") {
                        box = box.copy(width = word.substringAfter(':').toDouble(), widthIsPercent = word[1] == 'p')
                        continue
                    }
                    if (word.startsWith("abs:")) {
                        val (top, bottom, left) = word.split(":").drop(1).map { it.toDoubleOrNull() }
                        // An absolute box is the containing block of the boxes in it.
                        box = box.copy(relative = true, insets = MulticolBoxFlow.Insets(top, bottom, left))
                        continue
                    }
                    box = when (word) {
                        "rel" -> box.copy(relative = true)
                        "float" -> box.copy(floats = true)
                        "avoid" -> box.copy(avoid = true)
                        "whole" -> box.copy(whole = true)
                        "clone" -> box.copy(clone = true)
                        "span" -> box.copy(spanner = true)
                        "break" -> box.copy(breakBefore = true)
                        else -> word.drop(1).toDouble().let { px ->
                            when (word[0]) {
                                't' -> box.copy(top = px)
                                'b' -> box.copy(bottom = px)
                                'l' -> box.copy(left = px)
                                else -> box.copy(right = px)
                            }
                        }
                    }
                }
                at++
                out += box
            }
            return out
        }
    }

    private fun columns(text: String): Columns = text.split(" ").let { v ->
        Columns(v[0].toDouble(), v[1].toInt(), v[2].toDouble(), v[3].toDoubleOrNull(), v[4].toDoubleOrNull(),
            v[5] == "rows", v[6].toDouble(), v[7] == "auto")
    }

    @Test
    fun `B1 every row is laid out as Chrome does it`() {
        assertEquals(ROWS, chrome.size)
        for (row in chrome) {
            val (container, boxes, wanted, height) = row.split(" | ")
            val plan = MulticolBoxFlow.plan(Box("root", Reader(boxes).boxes()), columns(container))
            assertEquals(row, height.toDouble(), plan.heightPx, TOLERANCE)
            wanted.split(";").forEachIndexed { i, pieces ->
                val expected = pieces.trim().split(" ").filter { it.isNotEmpty() }.map { p -> p.split(",").map { it.toDouble() } }
                val actual = plan.pieces.filter { it.id == "${i + 1}" && it.height > 0.02 }
                    .map { listOf(it.x, it.y, it.width, it.height) }
                assertEquals("$row: pieces of box ${i + 1}: $actual", expected.size, actual.size)
                expected.zip(actual).forEach { (e, a) ->
                    e.indices.forEach { k -> assertEquals("$row: box ${i + 1}: $actual", e[k], a[k], TOLERANCE) }
                }
            }
        }
    }

    /**
     * Pages that the planner once laid out in another way than Chrome, or whose
     * rule in Chrome is not known: no plan, and the caller keeps its old path.
     */
    @Test
    fun `B5 shapes that differ from Chrome are refused`() {
        val rows = """
            110 3 10 - - - 0 balance | (60) (auto t10 (30 float wp:100))
            50 2 10 60 - - 0 auto | (10) (50 (auto float wp:100 (45 whole)) (120 whole)) (75)
            80 3 10 40 - - 0 auto | (0 rel (auto w:50 abs:-:-:- (45 whole) (100 t5 (80 whole))))
            30 1 10 40 - - 0 auto | (auto rel (auto (65 whole) (45)) (50 wp:50 abs:0:-:10))
            110 4 10 90 - - 0 auto | (50) (70 avoid (7) (auto break)) (7)
            110 4 10 90 - - 0 auto | (90) (125 (7)) (70 avoid (7) (auto t5 b10 break)) (7)
            150 4 10 60 - - 0 auto | (80 whole) (45 rel (80 whole (20 whole) (50)) (60 rel (5) (25) (80 t5 wp:50 abs:0:-:-)) (45 t10 avoid wp:100 abs:-:-:-))
        """.trimIndent().lines()
        for (row in rows) {
            val (container, boxes) = row.split(" | ")
            assertThrows(row, MulticolBoxFlow.Refused::class.java) {
                MulticolBoxFlow.plan(Box("root", Reader(boxes).boxes()), columns(container))
            }
        }
    }

    @Test
    fun `B2 a line of text is never cut`() {
        val text = Box("text", lineCount = 5, linePx = 20.0)
        val plan = MulticolBoxFlow.plan(Box("root", listOf(text)),
            Columns(100.0, 2, heightPx = 50.0, fillAuto = true))
        // Two whole lines per 50px column; the third column overflows sideways.
        assertEquals(listOf(0.0 to 50.0, 50.0 to 50.0, 100.0 to 20.0), plan.pieces.map { it.x to it.height })
        assertEquals(listOf(3), plan.rows.map { it.filled })
    }

    @Test
    fun `B3 shapes that nobody compared with a browser are refused`() {
        fun refused(columns: Columns, vararg boxes: Box) {
            assertThrows(MulticolBoxFlow.Refused::class.java) { MulticolBoxFlow.plan(Box("root", boxes.toList()), columns) }
        }
        val auto = Columns(100.0, 2, heightPx = 50.0, fillAuto = true)
        // Taller than a column: a whole box runs out of it, but this one has a break to choose.
        refused(auto, Box("1", listOf(Box("2", height = 30.0), Box("3", height = 30.0)), avoid = true))
        refused(auto, Box("1", height = 45.0, bottom = 10.0))                     // an edge in the closing border
        refused(auto.copy(fillAuto = false), Box("1", height = 20.0, top = 5.0, clone = true))
        refused(auto, Box("1", listOf(Box("2", height = 9.0, spanner = true)), top = 5.0))
        // Columns in a column: with a border, a declared height, a third level, or a search in a search.
        val inner = MulticolBoxFlow.Inner(2)
        val content = listOf(Box("2", height = 40.0))
        refused(auto, Box("1", content, columns = inner, top = 5.0))
        refused(auto, Box("1", content, columns = inner, height = 30.0))
        refused(auto, Box("1", listOf(Box("2", content, columns = inner)), columns = inner))
        refused(auto.copy(fillAuto = false), Box("1", content, columns = inner.copy(rowHeightPx = 20.0)))
    }

    /**
     * Wave 58 review: a row of no height never takes the cursor in, so the row
     * loops did not end. MUST FAIL (by the timeout) without the "rows of no
     * height" refusal in plan.
     */
    @Test(timeout = 10_000)
    fun `B4 rows of no height are refused, not walked for ever`() {
        fun refused(columns: Columns) {
            assertThrows(MulticolBoxFlow.Refused::class.java) {
                MulticolBoxFlow.plan(Box("root", listOf(Box("1", height = 10.0))), columns)
            }
        }
        // column-count:2; column-height:0; row-gap:0 — the reviewer's page.
        refused(Columns(100.0, 2, rowHeightPx = 0.0, wraps = true, rowGapPx = 0.0, fillAuto = true))
        // The default row gap (1em) does not help: the cursor follows the row top.
        refused(Columns(100.0, 2, rowHeightPx = 0.0, wraps = true, rowGapPx = 16.0, fillAuto = true))
        // column-height:100px; height:0, balanced: the used row is min(100, 0).
        refused(Columns(100.0, 2, heightPx = 0.0, rowHeightPx = 100.0, wraps = true))
        // column-wrap:wrap; height:0.
        refused(Columns(100.0, 2, heightPx = 0.0, wraps = true, fillAuto = true))
        // A negative gap that cancels the height: no period.
        refused(Columns(100.0, 2, rowHeightPx = 20.0, wraps = true, rowGapPx = -20.0, fillAuto = true))
    }

    private companion object {
        const val ROWS = 92
        /** Chrome reports 64ths, and the rows are written with two digits. */
        const val TOLERANCE = 0.05
    }
}
