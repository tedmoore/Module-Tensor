SampColl : MT_Module {

	var synth, buf, cb, startSamplesBuf, durSamplesBuf;

	*initClass {
		StartUp.defer {
			SynthDef(\MT_SampleColl,{
				arg buf, t_playOne, outBus, gate = 1, pauseGate = 1, startSamplesBuf, durSamplesBuf, cb;

				var sig, trig, rate, center_pos_seconds, sampleIndex;
				var dur_seconds, startPosition_seconds, graining_offset_seconds, sample_dur_seconds;
				var half_grain_dur_seconds;

				var graining,patternDur,playing,randomRate,grain_dur_seconds;

				//0         1          2        3           4
				# graining, patternDur, playing, randomRate, grain_dur_seconds = In.kr(cb,5);

				trig = Dust.kr(patternDur.reciprocal) * playing;
				trig = trig + t_playOne;
				sampleIndex = TIRand.kr(0,BufFrames.kr(startSamplesBuf),trig);
				rate = Select.kr(randomRate,[1,TExpRand.kr(0.5,2.0,trig)]);

				startPosition_seconds = Index.kr(startSamplesBuf,sampleIndex,SampleRate.ir.reciprocal);
				sample_dur_seconds = Index.kr(durSamplesBuf,sampleIndex,SampleRate.ir.reciprocal);

				half_grain_dur_seconds = grain_dur_seconds * 0.5;
				graining_offset_seconds = Select.kr(graining,[
					Index.kr(durSamplesBuf,sampleIndex,SampleRate.ir.reciprocal) * 0.5,
					TRand.kr(half_grain_dur_seconds,sample_dur_seconds - half_grain_dur_seconds,trig)
				]);

				dur_seconds = Select.kr(graining,[
					sample_dur_seconds / rate,
					grain_dur_seconds
				]);

				center_pos_seconds = startPosition_seconds + graining_offset_seconds;

				// TODO: investigate why TGrains2 won't work here
				// sig = TGrains2.ar(2,trig,buf,rate,center_pos_seconds,dur_seconds,TRand.kr(-1.0,1.0,trig),1,0.03,0.03);
				sig = TGrains.ar(2,trig,buf,rate,center_pos_seconds,dur_seconds,TRand.kr(-1,1,trig),1);

				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),pauseGate,doneAction:1);
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),gate,doneAction:2);
				Out.ar(outBus,sig);
			}).add;
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server,5);

		synth = Synth(\MT_SampleColl,[\cb,cb,\outBus,outBus_],target);

		MT_OpenDialogButton(
			parent: this,
			identifier: \selectFiles,
			state: ["choose files"],
			okFunc: {
				arg paths;
				this.pathsToBuf(target.server,SelectFiles(paths,recursive:false));
			},
			multipleSelection: true
		);

		// play 1 random sample with
		MT_Button(
			parent: this,
			identifier: \play1,
			state: ["1 random sample"],
			action: {synth.set(\t_playOne,1)}
		);

		this.addSlider(
			label: \dur,
			controlSpec: ControlSpec(0.01,1,\exp),
			action: nil,
			initVal: 0.1,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(4),synth)
		);

		this.addSlider(
			label: \patternDur,
			controlSpec: ControlSpec(0.01,6,\exp),
			action: nil,
			initVal: 0.1,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(1),synth)
		);

		// pattern play
		MT_Toggle(
			parent: this,
			identifier: \playPattern,
			states: [["paused",Color.black,Color.red],["playing",Color.black,Color.green]],
			action: nil,
			synthParamTarget: SynthParamTarget(cb.subBus(2),synth)
		);

		MT_Toggle(
			parent: this,
			identifier: \grain,
			states: [["play through",Color.black,Color.green],["play grains",Color.black,Color.yellow]],
			action: nil,
			synthParamTarget: SynthParamTarget(cb.subBus(0),synth)
		);

		MT_Toggle(
			parent: this,
			identifier: \randomRates,
			states: [["constant rate"],["random rates"]],
			action: nil,
			synthParamTarget: SynthParamTarget(cb.subBus(3),synth)
		);

		this.finishGUI;

		action.value(this);
	}

	pathsToBuf {
		arg s, pathsArray;
		var currIndex = 0;
		var maxChannels = 1;
		var totalFrames = 0;
		var starts = OrderedIdentityDictionary.new;
		var remainingJobs = pathsArray.size;

		buf !? (_.free);
		startSamplesBuf !? (_.free);
		durSamplesBuf !? (_.free);

		buf = Buffer(s);
		startSamplesBuf = Buffer(s);
		durSamplesBuf = Buffer(s);

		pathsArray.do{
			arg p;
			SoundFile.use(p,{
				arg sf;
				starts[p.asSymbol] = totalFrames;
				totalFrames = totalFrames + sf.numFrames;
			});
		};

		starts.keysValuesDo{
			arg p, start;
			fork{
				var b = Buffer.read(s,p);

				s.sync;

				b.numChannels.do{
					arg chan;
					FluidBufCompose.processBlocking(s,b,startChan:chan,numChans:1,destination:buf,destStartFrame:start,destStartChan:0,destGain:1,gain:b.numChannels.reciprocal);
				};

				s.sync;

				b.free;

				remainingJobs = remainingJobs - 1;

				if(remainingJobs == 0){

					s.sync;

					startSamplesBuf = Buffer.loadCollection(s,starts.collect{arg v; v});

					durSamplesBuf = Buffer.loadCollection(s,starts.size.collect{
						arg i;
						var return = 0;
						if(i < (starts.size-1)){
							return = starts.atIndex(i+1) - starts.atIndex(i);
						}{
							return = buf.numFrames - starts.atIndex(i);
						};
						return;
					});

					s.sync;

					synth.set(\buf,buf,\startSamplesBuf,startSamplesBuf,\durSamplesBuf,durSamplesBuf);
				};
			};
		};
	}

	free {
		this.removeAssignmentsFromHIDManager;
		win.close;
		synth.set(\gate,0);
		buf !? (_.free);
		startSamplesBuf !? (_.free);
		durSamplesBuf !? (_.free);
		cb.free;
	}

	run {
		arg bool;
		if(bool){ synth.run(true) };
		synth.set(\pauseGate,bool.asInteger);
	}
}
