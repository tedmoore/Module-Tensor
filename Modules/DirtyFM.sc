DirtyFM : MT_Module {

	var <synth, cb;

	*initClass {
		StartUp.defer {
			SynthDef(\cm_dirtyFM,{
				arg outBus, gate = 1, pauseGate = 1, cb;
				var sig;
				var lfos = LFDNoise3.ar(0.2.dup,0.1,1.1);
				var mod_square_width, car_square_width, index, modSelect, carSelect, modSig;
				var sin, tri, pul, saw, env;
				var localIn = LocalIn.ar(2);
				var carFreq, modFreq, dustRate, distortion, feedback;

				//carFreq = 400, modFreq = 50, dustRate = 5, distortion = 40, feedback = 0,
				# carFreq, modFreq, dustRate, distortion, feedback = In.kr(cb,5);

				index = DelayC.ar(Mix(localIn),0.1,TRand.kr(0.0,1.0,Dust.kr(dustRate))).linlin(-1,1,5,20);

				modFreq = modFreq + (localIn * index * ZeroCrossing.ar(localIn) * feedback.dbamp);

				modFreq = modFreq.abs;

				mod_square_width = LFDNoise3.ar(0.2.dup).range(0.1,0.9);
				car_square_width = LFDNoise3.ar(0.2.dup).range(0.1,0.9);

				modSelect = TIRand.kr(0,4,Dust.kr(dustRate));
				modSig = SelectX.ar(modSelect,[
					SinOsc.ar(modFreq * lfos,0,modFreq * index),
					LFTri.ar(modFreq * lfos,0,modFreq * index),
					LFPulse.ar(modFreq * lfos,0,mod_square_width,2,-1) * modFreq * index,
					LFSaw.ar(modFreq * lfos,modFreq * index),
					(EnvGen.ar(Env.perc(0,1.0/(modFreq + 0.01),2).circle) - 1) * modFreq * index
				]);

				modSig = LeakDC.ar(modSig);

				carSelect = TIRand.kr(0,4,Dust.kr(dustRate));
				//sig = GrainFM.ar(2,trig,dur,carFreq,modFreq,index,pan,mul:-10.dbamp);

				carFreq = (carFreq * TRand.kr(-3,3,Dust.kr(0.05)).midiratio) + modSig;

				//carFreq.poll(label:"carFreq");

				sin = SinOsc.ar(carFreq);
				tri = LFTri.ar(carFreq);
				pul = LFPulse.ar(carFreq,0,car_square_width,2,-1);
				saw = LFSaw.ar(carFreq);
				env = (EnvGen.ar(Env.perc(0,1.0/(carFreq + 0.01),2).circle) - 1);

				sig = SelectX.ar(carSelect,[
					sin,
					tri,
					pul,
					saw,
					env
				]);
				//SendReply.ar(trig,"/fm",[carFreq,modFreq]);
				//sig = LeakDC.ar(sig);
				sig = (sig * distortion.dbamp).tanh;

				sig = LeakDC.ar(sig);

				LocalOut.ar(DelayC.ar(sig.reverse,0.1,LFDNoise1.ar(0.5).range(0,0.1)));
				//Amplitude.kr([sin,tri,pul,saw,env]).poll(label:"amps");

				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),gate,doneAction:2);
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),pauseGate,doneAction:1);
				Out.ar(outBus,sig);
			}).add;
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server,5);

		synth = Synth(\cm_dirtyFM,[\outBus,outBus_,\cb,cb],target);

		// carFreq
		this.addSlider(
			label: \carFreq,
			controlSpec: ControlSpec(20,1000,\exp),
			action: nil,
			initVal: 400,
			initAction: true,
			synthParamTarget:SynthParamTarget(cb.subBus(0),synth)
		);

		// modFreq
		this.addSlider(
			label: \modFreq,
			controlSpec: ControlSpec(0.1,1000,\exp),
			action: nil,
			initVal: 50,
			initAction: true,
			synthParamTarget:SynthParamTarget(cb.subBus(1),synth)
		);

		// dustRate
		this.addSlider(
			label: \dustRate,
			controlSpec: ControlSpec(0.1,100,\exp),
			action: nil,
			initVal: 5,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(2),synth)
		);

		// distortion
		this.addSlider(
			label: \distortion,
			controlSpec: ControlSpec(0,80),
			action: nil,
			initVal: 40,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(3),synth)
		);

		// feedback
		this.addSlider(
			label: \feedback,
			controlSpec: ControlSpec(-130,0,\lin),
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(4),synth)
		);

		this.finishGUI;

		action.(this);
	}

	free {
		this.removeAssignmentsFromHIDManager;
		cb.free;
		synth.set(\gate,0);
		win.close;
	}

	run {
		arg bool;
		if(bool){ synth.run(true) };
		synth.set(\pauseGate,bool.asInteger);
	}
}