Looper : MT_Module {

	var buf,synth,cb;

	*initClass {
		StartUp.defer {
			SynthDef(\cm_looper,{
				arg inBus, outBus, buf, pauseGate = 1, gate = 1, cb;
				var in, loop, trig, duration, phs, playDuration, time, env;
				var rate, rec, dust, dustRate;
				# rate, rec, dust, dustRate = In.kr(cb,4);
				duration = Latch.kr(Timer.kr(Changed.kr(rec)),1-rec);
				//duration.poll;
				in = In.ar(inBus,ModuleTensor.numChannelsPerBus);
				in = in * EnvGen.kr(Env.dadsr(0.03,0.03,0,1,0.03,1,\lin),rec);

				rec = DelayN.kr(rec,0.03,0.03);
				RecordBuf.ar(in,buf,run:rec,loop:rec,trigger:rec);

				trig = Select.kr(dust,[Impulse.kr(max((duration/rate).reciprocal,0.05)),Dust.kr(dustRate)]);
				phs = Phasor.ar(trig,rate,0,SampleRate.ir*duration);
				time = (phs / rate) / SampleRate.ir;
				playDuration = duration / rate;
				env = Select.ar(time < 0.03,[
					K2A.ar(1.0),
					time.linlin(0,0.03,0,1)
				]);
				env = Select.ar(time >= (playDuration - 0.03),[
					env,
					time.linlin(playDuration - 0.03,playDuration,1,0),
				]);
				loop = BufRd.ar(4,buf,phs,1,4) * env;
				loop = loop * EnvGen.kr(Env.asr(0.03,1,0.03),gate,doneAction:2);
				loop = loop * EnvGen.kr(Env.asr(0.03,1,0.03),pauseGate,doneAction:1);

				Out.ar(outBus,loop);
			}).add;
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;
		var buttonWidth = 35;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server,4);

		buf = Buffer.alloc(target.server,target.server.sampleRate*8,2);

		synth = Synth(\cm_looper,[
			\inBus,inBus_,
			\outBus,outBus_,
			\cb,cb,
			\buf,buf
		],target);

		// rec button
		MT_Toggle(
			parent: this,
			identifier: "rec",
			states: [["not recording",Color.black,Color.white],["recording",Color.black,Color.green]],
			action: nil,
			synthParamTarget: SynthParamTarget(cb.subBus(1),synth)
		);

		// rate slider
		MT_Slider(
			parent: this,
			label: \rate,
			controlSpec: ControlSpec(0.05,3,\exp),
			action: nil,
			initVal: 1,
			synthParamTarget: SynthParamTarget(cb.subBus(0),synth)
		);

		// random rate button
		MT_Button(
			parent: this,
			identifier: "randomRate",
			state: ["random rate",Color.black,Color.green(0.9)],
			action: {
				saveItems['rate'].valueAction_(saveItems['rate'].controlSpec.map(rrand(0.0,1.0)),StateSaver.active);
			}
		);

		// dust button
		MT_Toggle(
			parent: this,
			identifier: "dust",
			states: [["straight",Color.black,Color.white],["dust",Color.black,Color.blue(0.8)]],
			action: nil,
			synthParamTarget: SynthParamTarget(cb.subBus(2),synth)
		);

		// dust rate sl
		MT_Slider(
			parent: this,
			label: \dustRate,
			controlSpec: ControlSpec(0.5,10,\exp),
			action: nil,
			initVal: 1,
			synthParamTarget: SynthParamTarget(cb.subBus(3),synth)
		);

		[
			"1/2", // octave down
			"3/4", // down a fourth
			"7/8", // sub tonic
			"1",   // unison
			"9/8", // super tonic
			"5/4", // up major 3rd
			"3/2", // up P5
			"7/4", // up m7
			"2",   // 8va
			"9/4", // 8va + M2
			"5/2", // 8va + M3
			"11/4",// 8va + TT
			"3"    // 8va + P5
		].do{
			arg t, i;
			var num, but;

			MT_Button(
				parent: this,
				identifier: "transp%".format(i).asSymbol,
				state: [t],
				action: {
					saveItems[\rate].valueAction_(t.interpret,StateSaver.active);
				}
			).maxWidth_(40);
		};

		this.finishGUI;

		action.value(this);
	}

	free {
		synth.set(\gate,0);
		win.close;
		this.removeAssignmentsFromHIDManager;
		cb.free;
	}

	run {
		arg bool;
		if(bool){ synth.run(true) };
		synth.set(\pauseGate,bool.asInteger);
	}
}
