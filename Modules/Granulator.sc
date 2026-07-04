Granulator : MT_Module {
	classvar <maxRecordingLength = 8, <controlBusWidth = 8;
	var	buf, <synth, cb;

	*initClass {
		StartUp.defer {
			SynthDef(\mod_granulator_2Chan,{
				arg buf, outBus, gate = 1, pauseGate = 1, inBus, cb;
				var pan, trig, sig, duration, in;
				var size, rate, loc, impulse, density, length, recording, isLoadedFile, loadedFileDuration;
				//0     1     2    3        4        5          6             7
				# size, rate, loc, impulse, density, recording, isLoadedFile, loadedFileDuration = In.kr(cb,Granulator.controlBusWidth);

				duration = Latch.kr(Timer.kr(Changed.kr(recording)),1-recording);
				duration = min(duration,Granulator.maxRecordingLength);
				duration = Select.kr(isLoadedFile,[duration,loadedFileDuration]);

				in = In.ar(inBus,2).sum * 0.5;
				in = in * EnvGen.kr(Env.dadsr(0.03,0.03,0,1,0.03,1,\lin),recording);
				recording = TDelay.kr(recording,0.03);
				RecordBuf.ar(in,buf,run:recording,loop:0,trigger:recording);

				trig = Select.ar(impulse,[
					Dust.ar(min(size.reciprocal*0.5*density,60)),
					Impulse.ar(min(size.reciprocal*density,60))
				]);
				pan = TRand.ar(-1,1,trig);
				loc = LinLin.kr(loc,0,1,size*0.5,duration-(size*0.5));

				[size, rate, loc, impulse, density, recording, isLoadedFile, loadedFileDuration].poll;
				sig = TGrains.ar(2,trig,buf,rate,loc,size,pan,1);

				// OUTPUT
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),gate,doneAction:2);
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),pauseGate,doneAction:1);
				Out.ar(outBus,sig);
			}).add;
		}
	}


	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		buf = Buffer.alloc(target.server,target.server.sampleRate*Granulator.maxRecordingLength);
		cb = Bus.control(target.server,Granulator.controlBusWidth);

		synth = Synth(\mod_granulator_2Chan,[
			\inBus,inBus_,
			\outBus,outBus_,
			\cb,cb,
			\buf,buf
		],target);

		MT_OpenDialogButton(
			parent: this,
			identifier: \loadFile,
			state: ["Load File"],
			okFunc: { arg path;
				buf !? (_.free);
				Buffer.read(target.server,path,action:{
					arg b;
					buf = b;
					buf.normalize;
					synth.set(\buf,buf);
					cb.setAt(6,buf.duration);
					cb.setAt(7,1);
				});
			},
			cancelFunc: nil,
			multipleSelection: false,
			defaultPath: nil
		);

		// record button
		MT_Toggle(
			parent: this,
			identifier: \rec,
			states: [["Not Recording",Color.black,Color.gray],["Recording",Color.white,Color.blue]],
			action: {
				arg b;
				cb.setAt(5,b.value);
				cb.setAt(6,0);
			},
			synthParamTarget: SynthParamTarget()
		);

		//density sl
		MT_Slider(
			parent: this,
			label: \density,
			controlSpec: ControlSpec(0,20),
			action: nil,
			initVal: 1,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(4),synth);
		);

		// grain Size Sl
		MT_Slider(
			parent: this,
			label: \grainSize,
			controlSpec: ControlSpec(0.005, 0.5, \exp),
			action: nil,
			initVal: 0.1,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(0),synth)
		);

		// loc slider
		MT_Slider(
			parent: this,
			label: \loc,
			controlSpec: nil.asSpec,
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(2),synth)
		);

		// rate slider
		MT_Slider(
			parent: this,
			label: \rate,
			controlSpec: ControlSpec(0.05,3,\exp),
			action: nil,
			initVal: 1,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(1),synth)
		);

		// RANDOM POS
		MT_Button(
			parent: this,
			identifier: \randomPos,
			state: ["Rand Pos"],
			action: { saveItems[\loc].valueAction_(saveItems[\loc].controlSpec.map(rrand(0.0,1.0)),StateSaver.active) }
		);

		// RANDOM RATE
		MT_Button(
			parent: this,
			identifier: \randRate,
			state: ["Rand Rate"],
			action: { saveItems[\rate].valueAction_(saveItems[\rate].controlSpec.map(rrand(0.0,1.0)),StateSaver.active) }
		);

		// RANDOM SIZE
		MT_Button(
			parent: this,
			identifier: \randSize,
			state: ["Rand Size"],
			action: { saveItems[\grainSize].valueAction_(saveItems[\grainSize].controlSpec.map(rrand(0.0,1.0)),StateSaver.active) }
		);

		// IMPULSE
		MT_Toggle(
			parent: this,
			identifier: \dustOrImpulse,
			states: [["Dust",Color.white,Color.blue],["Impul",Color.blue,Color.white]],
			action: nil,
			synthParamTarget: SynthParamTarget(cb.subBus(3),synth)
		);

		this.finishGUI;

		action.value(this);
	}

	free {
		synth.set(\gate,0);
		win.close;
		this.removeAssignmentsFromHIDManager;
		cb.free;
		buf.free;
	}

	run {
		arg bool;
		if(bool){ synth.run(true) };
		synth.set(\pauseGate,bool.asInteger);
	}
}
