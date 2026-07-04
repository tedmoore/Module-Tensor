ConcatMod : MT_Module {
	classvar <nMFCCs = 13;
	var synth, tree, ds_play, audioBuf, cb;

	*createDataSet {
		arg server, name = "default_name", sourceFilesArray, noveltySliceThresh = 0.6;
		server.waitForBoot{
			var sourceBuf = Buffer(server);
			var sourceMono;
			var pos = 0;
			var hopSize = 512;
			var minSliceLength;
			var source_indices = Buffer(server);
			var features_buf = Buffer(server); // a buffer for writing the MFCC analyses into
			var stats_buf = Buffer(server);  // a buffer for writing the statistical summary of the MFCC analyses into
			var flat_buf = Buffer(server);
			var loud = Buffer(server);
			var scaled = Buffer(server);
			var median_loud = Buffer(server);
			var ds_play_dict = Dictionary.newFrom([
				"data",Dictionary.new,
				"cols",3
			]);
			var ds_loud = FluidDataSet(server);
			var ds = FluidDataSet(server);
			var tree = FluidKDTree(server,2);

			sourceFilesArray.do{
				arg path;
				var buf = Buffer.read(server,path);
				path.postln;
				server.sync;
				FluidBufCompose.processBlocking(server,buf,destStartFrame:pos,destination:sourceBuf,action:{buf.free});
				pos = pos + SoundFile.use(path,{arg sf; sf.numFrames});
				server.sync;
			};

			if(sourceBuf.numChannels > 1){
				sourceMono = Buffer(server);
				FluidBufCompose.processBlocking(server,sourceBuf,startChan:0,numChans:1,destination:sourceMono,gain:-6.dbamp);
				FluidBufCompose.processBlocking(server,sourceBuf,startChan:1,numChans:1,destination:sourceMono,gain:-6.dbamp,destGain:1);
			}{
				sourceMono = sourceBuf;
			};

			minSliceLength = ((0.1 * sourceMono.sampleRate) / hopSize).ceil.asInteger;

			FluidBufNoveltySlice.processBlocking(server,sourceMono,indices:source_indices,algorithm:1,threshold:noveltySliceThresh,minSliceLength:minSliceLength);

			server.sync;

			source_indices.loadToFloatArray(action:{
				arg slices_array;

				if(slices_array[0] != 0){slices_array = [0] ++ slices_array};
				if(slices_array.last != sourceMono.numFrames){slices_array = slices_array ++ [sourceMono.numFrames]};

				slices_array.doAdjacentPairs{
					arg start_frame, end_frame, slice_index;
					var num_frames = end_frame - start_frame;
					var id = "slice-%".format(slice_index);

					"analyzing slice: % / %".format(slice_index + 1,slices_array.size - 1).postln;

					FluidBufLoudness.processBlocking(server,sourceMono,start_frame,num_frames,features:loud,select:[\loudness]);
					FluidBufScale.processBlocking(server,loud,destination:scaled,inputLow:-60,inputHigh:0,clipping:3);
					FluidBufMFCC.processBlocking(server,sourceMono,start_frame,num_frames,features:features_buf,startCoeff:1,numCoeffs:ConcatMod.nMFCCs);
					FluidBufStats.processBlocking(server,features_buf,stats:stats_buf,select:[\mean],weights:scaled);
					FluidBufFlatten.processBlocking(server,stats_buf,destination:flat_buf);

					FluidBufStats.processBlocking(server,loud,stats:median_loud,select:[\mid]);

					ds.addPoint(id,flat_buf);
					ds_loud.addPoint(id,median_loud);
					ds_play_dict["data"][id] = [start_frame, num_frames];

					if((slice_index % 100) == 99){server.sync};
				};

				server.sync;

				FluidNormalize(server).fitTransform(ds,ds);
				tree.fit(ds);

				ds_loud.dump{
					arg dict;
					var ds_play;
					var dir = File.realpath(ConcatMod.class.filenameSymbol).dirname+/+name;

					dict["data"].keysValuesDo{
						arg k, v;
						ds_play_dict["data"][k] = ds_play_dict["data"][k] ++ v;
					};

					ds_play = FluidDataSet(server).load(ds_play_dict);

					dir.mkdir;

					tree.write(dir+/+"tree.json");
					ds_play.write(dir+/+"ds_play.json");
					sourceMono.write(dir+/+"audio.wav","wav");

					"done".postln;

					ds.print;
					ds_play.print;

					source_indices.loadToFloatArray(action:{
						arg indices_array;

						// post the results so that you can tweak the parameters and get what you want
						"found % slices".format(indices_array.size-1).postln;
						"average length: % seconds".format((sourceMono.duration / (indices_array.size-1)).round(0.001)).postln;
					});

				};

			});
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;
		var randorder, folders;

		this.connectWithParent(parent_);

		tree = FluidKDTree(target.server,2);
		ds_play = FluidDataSet(target.server);
		cb = Bus.control(target.server,2);

		synth = {
			arg in_bus, out_bus, pauseGate = 1, gate = 1, sourceMono, c_b, predicting = 1;
			var in = Mix(In.ar(in_bus,ModuleTensor.numChannelsPerBus));
			var mfccs = FluidMFCC.kr(in,startCoeff:1);
			var loudness = FluidLoudness.kr(in,select:[\loudness]);
			var mfccbuf = LocalBuf(ConcatMod.nMFCCs);
			var outbuf = LocalBuf(6);
			var noveltyThresh, trig, vol;
			var neighbour1, neighbour2, starts, nums, ends, phs, sig, sourceloudness;

			# noveltyThresh, vol = In.kr(c_b,2);

			trig = A2K.kr(Trig1.ar(FluidNoveltySlice.ar(in,1,threshold:noveltyThresh),0.1));

			mfccs = FluidStats.kr(mfccs,40)[0];
			mfccs = MinMaxScaler.kr(mfccs,Impulse.kr(15.reciprocal));
			FluidKrToBuf.kr(mfccs,mfccbuf);

			trig = (PulseCount.kr(trig) + [0,1]) % 2;
			tree.kr(trig * predicting,mfccbuf,outbuf,2,lookupDataSet:ds_play);

			neighbour1 = FluidBufToKr.kr(outbuf,numFrames:3);
			neighbour2 = FluidBufToKr.kr(outbuf,3,3);

			starts = [neighbour1[0],neighbour2[0]];
			nums = [neighbour1[1],neighbour2[1]];
			ends = starts + nums;
			sourceloudness = [neighbour1[2],neighbour2[2]];

			phs = Phasor.ar(trig,TRand.kr(-1.midiratio,1.midiratio,trig),starts,ends,starts);
			sig = BufRd.ar(1,sourceMono,phs,1,4);
			sig = sig * loudness.dbamp;
			sig = sig * (loudness > -60).lag(0.03) * (sourceloudness > -60).lag(0.03);

			sig = Limiter.ar(sig * 10.dbamp);

			sig = sig * predicting.lag(0.03);

			sig = sig * PauseFreeGate(gate,pauseGate);

			Out.ar(out_bus,sig);
			nil;
		}.play(target,args:[\out_bus,outBus_,\in_bus,inBus_,\sourceMono,audioBuf,\c_b,cb]);

		folders = PathName(File.realpath(ConcatMod.class.filenameSymbol).dirname).folders;

		MT_PopUpMenu(
			parent: this,
			identifier: \folder,
			items: folders.collect{
				arg pn;
				var folder_name = pn.folderName;
				folder_name.postln;
				folder_name;
			},
			action: {
				arg pum_;
				this.loadFolder(target.server,folders[pum_.value]);
			}
		);

		randorder = Pxrand((0..(saveItems[\folder].items.size-1)),inf).asStream;

		this.addSlider(
			label: \noveltyThresh,
			controlSpec: ControlSpec(0,2),
			action: nil,
			initVal: 0.5,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(0),synth)
		);

		this.addSlider(
			label: \vol,
			controlSpec: ControlSpec(-130,12,-3),
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(1),synth)
		);

		MT_Button(
			parent: this,
			identifier: \randomSource,
			state: ["Random Source"],
			action: {
				var new = randorder.next;
				while({
					new == saveItems[\folder].value;
				},{
					new = randorder.next;
				});
				saveItems[\folder].valueAction_(new,StateSaver.active);
		});

		this.finishGUI;

		saveItems[\folder].valueAction_(0,StateSaver.active);

		action.(this);
	}

	loadFolder {
		arg server, folder;
		fork{
			synth.set(\predicting,0);
			server.sync;
			audioBuf.free;
			server.sync;
			audioBuf = Buffer.read(server,folder.fullPath+/+"audio.wav");
			tree.read(folder.fullPath+/+"tree.json");
			ds_play.read(folder.fullPath+/+"ds_play.json");
			server.sync;
			synth.set(\sourceMono,audioBuf);
			server.sync;
			synth.set(\predicting,1);
		};
	}

	free {
		this.removeAssignmentsFromHIDManager;
		synth.set(\gate,0);
		tree.free;
		ds_play.free;
		win.close;
	}

	run {
		arg bool;
		if(bool){ synth.run(true) };
		synth.set(\pauseGate,bool.asInteger);
	}
}